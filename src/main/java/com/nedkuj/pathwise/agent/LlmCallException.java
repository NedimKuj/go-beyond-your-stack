package com.nedkuj.pathwise.agent;

/**
 * The LLM provider refused or failed the call.
 *
 * @param retryable whether another attempt could succeed: true for rate limits, overload and
 *     server errors, false for a bad key or a rejected request
 */
class LlmCallException extends RuntimeException {

    private final boolean retryable;

    LlmCallException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    boolean retryable() {
        return retryable;
    }
}
