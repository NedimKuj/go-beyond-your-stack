package com.nedkuj.pathwise.agent;

import java.util.List;

/**
 * Who wrote an agent answer, shown next to it in the API and the UI.
 *
 * @param model the model that answered; {@code null} when the built-in rules did
 * @param fallbackReason why the main model did not answer, in words for the person; {@code null} when it did
 * @param notices what went wrong on the way; empty when the main model answered cleanly
 */
public record Provenance(
        AnswerSource source, String model, FallbackReason fallbackReason, List<String> notices, long durationMillis) {

    public Provenance {
        notices = List.copyOf(notices);
    }

    /** The built-in rules answered without asking any model, because there was nothing to ask. */
    public static Provenance rulesOnly() {
        return new Provenance(AnswerSource.FALLBACK, null, null, List.of(), 0);
    }

    /** Whether a model wrote the answer, the main one or a backup. */
    public boolean byLlm() {
        return source != AnswerSource.FALLBACK;
    }

    /** Whether a backup model wrote the answer, after the main one could not. */
    public boolean byBackup() {
        return source.isBackup();
    }
}
