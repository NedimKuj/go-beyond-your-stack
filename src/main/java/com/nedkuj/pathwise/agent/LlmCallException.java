package com.nedkuj.pathwise.agent;

import java.time.Duration;
import java.util.Optional;

/** The LLM provider refused or failed the call. */
class LlmCallException extends RuntimeException {

    private final boolean retryable;
    private final boolean rateLimited;
    private final Duration retryAfter;

    /**
     * @param retryable whether another attempt could succeed: true for rate limits, overload and
     *     server errors, false for a bad key or a rejected request
     */
    LlmCallException(String message, boolean retryable, Throwable cause) {
        this(message, retryable, false, null, cause);
    }

    /**
     * @param rateLimited whether the provider asked us to slow down (429)
     * @param retryAfter how long the provider asked us to wait before the next call, or {@code null} when it did not say
     */
    LlmCallException(String message, boolean retryable, boolean rateLimited, Duration retryAfter, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
        this.rateLimited = rateLimited;
        this.retryAfter = retryAfter;
    }

    boolean retryable() {
        return retryable;
    }

    boolean rateLimited() {
        return rateLimited;
    }

    /** How long the provider asked us to wait, when it said. */
    Optional<Duration> retryAfter() {
        return Optional.ofNullable(retryAfter);
    }
}
