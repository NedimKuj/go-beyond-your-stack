package com.nedkuj.pathwise.agent.eval;

import com.nedkuj.pathwise.agent.FallbackReason;

/**
 * How one run of one case went.
 *
 * @param verdict whether a model's answer was used and was right, used and wrong, or dropped for the rules
 * @param modelAnswers answers the model gave that reached the task's checks, retries and backup included
 * @param rejectedAnswers of those, the ones the checks threw out as invented or malformed
 * @param reason why the main model did not answer; {@code null} when it did
 */
public record EvalResult(
        String task, String caseName, String trial, Verdict verdict, int modelAnswers, int rejectedAnswers,
        FallbackReason reason, long durationMillis) {

    public enum Verdict {
        /** A model answered, its answer passed the checks and met the case's expectation. */
        VALID,
        /** A model answered and passed the checks, but missed the case's expectation. */
        WRONG,
        /** No usable model answer: the built-in rules answered. */
        FELL_BACK
    }
}
