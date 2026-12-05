package com.nedkuj.pathwise.agent.eval;

import com.nedkuj.pathwise.agent.LlmTask;
import java.util.function.Predicate;

/**
 * One fixed question for one agent task, with what a good answer must get right beyond the task's
 * own checks.
 *
 * @param name what the case asks, for the report
 * @param task the question, built from fixed inputs
 * @param expected what a good answer gets right, in words for the report
 * @param meetsExpectation the same, as code; run on answers the task's checks already accepted
 * @param goodAnswer a correct answer as the model would write it, played back offline
 * @param <R> the task's checked result
 */
public record EvalCase<R>(
        String name, LlmTask<?, R> task, String expected, Predicate<R> meetsExpectation, String goodAnswer) {

    public static <R> EvalCase<R> of(
            String name, LlmTask<?, R> task, String expected, Predicate<R> meetsExpectation, String goodAnswer) {
        return new EvalCase<>(name, task, expected, meetsExpectation, goodAnswer);
    }

    /** The task's short name, such as {@code goal}. */
    public String taskName() {
        return task.name();
    }

    @Override
    public String toString() {
        return task.name() + ": " + name;
    }
}
