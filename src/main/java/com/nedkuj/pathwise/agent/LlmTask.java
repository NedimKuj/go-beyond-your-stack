package com.nedkuj.pathwise.agent;

/**
 * One question the agent puts to the LLM: the rules, the data, the shape of the answer and how to
 * check it. {@link LlmGateway} does the calling, timing out, retrying and falling back, so a task
 * only says what to ask and what counts as a usable answer.
 *
 * @param <A> the answer exactly as the model gives it, before any checks; a record the JSON maps onto
 * @param <R> the checked result the caller uses
 */
public interface LlmTask<A, R> {

    /** A short name for logs and metrics, such as {@code goal} or {@code step-order}. */
    String name();

    /** The record the model's JSON answer maps onto. */
    Class<A> answerType();

    /**
     * The system prompt: the rules, and any fixed reference data such as the skill catalog. The JSON
     * format the answer must follow is added after it.
     */
    String instructions();

    /**
     * The data for this call, inside tags. Text a person typed must go through
     * {@link LlmText#asData(String)} first.
     */
    String input();

    /**
     * Checks the raw answer against what the code knows to be true, and turns it into the result.
     *
     * @throws InvalidLlmOutputException with a reason the model gets on its next attempt
     */
    R check(A answer);

    /** The JSON the {@link FailureDrill#INVENTED_SKILLS} drill plays: well formed, but naming skills that don't exist. */
    String inventedAnswer();

    /**
     * The most tokens one answer may take, thinking included. Most tasks keep the shared cap; a task
     * whose answer grows with its input raises it, so a long answer is not cut off halfway.
     *
     * @param sharedCap the cap set in {@code pathwise.agent.max-output-tokens}
     */
    default int maxOutputTokens(int sharedCap) {
        return sharedCap;
    }

    /** The last notice when the fallback answers, for example "Matched your goal by keywords instead." */
    String fallbackNote();
}
