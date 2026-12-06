package com.nedkuj.pathwise.agent;

import java.time.Duration;

/** A profile asked the AI coach more often than {@code pathwise.agent.requests-per-minute} allows. */
public class CoachRateLimitedException extends RuntimeException {

    private final Duration retryAfter;

    public CoachRateLimitedException(int perMinute, Duration retryAfter) {
        super("The AI coach takes at most %d questions a minute from one profile. Try again in %d seconds."
                .formatted(perMinute, Math.max(1, retryAfter.toSeconds())));
        this.retryAfter = retryAfter;
    }

    /** How long until the next question is let through. */
    public Duration retryAfter() {
        return retryAfter;
    }

    /** {@link #retryAfter()} in whole seconds, rounded up, for a {@code Retry-After} header. */
    public long retryAfterSeconds() {
        return Math.max(1, (retryAfter.toMillis() + 999) / 1000);
    }
}
