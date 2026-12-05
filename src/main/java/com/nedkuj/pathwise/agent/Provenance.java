package com.nedkuj.pathwise.agent;

import java.util.List;

/**
 * Who wrote an agent answer, shown next to it in the API and the UI.
 *
 * @param fallbackReason why the fallback answered, in words for the person; {@code null} when the LLM did
 * @param notices what went wrong on the way; empty when the LLM answered cleanly
 */
public record Provenance(AnswerSource source, FallbackReason fallbackReason, List<String> notices, long durationMillis) {

    public Provenance {
        notices = List.copyOf(notices);
    }

    public boolean byLlm() {
        return source == AnswerSource.LLM;
    }
}
