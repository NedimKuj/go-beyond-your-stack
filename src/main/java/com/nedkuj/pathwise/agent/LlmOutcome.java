package com.nedkuj.pathwise.agent;

import java.util.List;

/**
 * What came of one {@link LlmTask}: a checked answer, or the reason the caller must use its fallback.
 *
 * @param <R> the task's checked result
 */
public sealed interface LlmOutcome<R> {

    /** What went wrong on the way, such as a failed attempt; ends with the task's fallback note when it fell back. */
    List<String> notices();

    long durationMillis();

    /** Who answered and why, ready to put on a response. */
    Provenance provenance();

    /**
     * A model answered.
     *
     * @param source {@link AnswerSource#LLM} for the main model, {@link AnswerSource#BACKUP_LLM} or {@link AnswerSource#GEMINI} for a backup
     * @param missedBecause why the main model did not answer when the backup did; {@code null} otherwise
     */
    record Answered<R>(
            R value, AnswerSource source, String model, FallbackReason missedBecause, List<String> notices,
            long durationMillis) implements LlmOutcome<R> {

        public Answered {
            if (source == AnswerSource.FALLBACK) {
                throw new IllegalArgumentException("A model answer cannot come from the fallback");
            }
            notices = List.copyOf(notices);
        }

        @Override
        public Provenance provenance() {
            return new Provenance(source, model, missedBecause, notices, durationMillis);
        }
    }

    /** No model gave a usable answer; {@code reason} is why the main model did not. */
    record FellBack<R>(FallbackReason reason, List<String> notices, long durationMillis) implements LlmOutcome<R> {

        public FellBack {
            notices = List.copyOf(notices);
        }

        @Override
        public Provenance provenance() {
            return new Provenance(AnswerSource.FALLBACK, null, reason, notices, durationMillis);
        }
    }
}
