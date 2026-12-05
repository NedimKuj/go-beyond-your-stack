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

    record Answered<R>(R value, List<String> notices, long durationMillis) implements LlmOutcome<R> {

        public Answered {
            notices = List.copyOf(notices);
        }

        @Override
        public Provenance provenance() {
            return new Provenance(AnswerSource.LLM, null, notices, durationMillis);
        }
    }

    record FellBack<R>(FallbackReason reason, List<String> notices, long durationMillis) implements LlmOutcome<R> {

        public FellBack {
            notices = List.copyOf(notices);
        }

        @Override
        public Provenance provenance() {
            return new Provenance(AnswerSource.FALLBACK, reason, notices, durationMillis);
        }
    }
}
