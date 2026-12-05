package com.nedkuj.pathwise.agent;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * Stops calling the LLM after a run of failed goals, so people get the fallback at once instead of
 * waiting out a timeout on every request while the provider is down. After {@code openFor} it lets
 * one trial call through: success closes it again, failure opens it for another round.
 *
 * <p>Only failures to reach a working model count (timeouts, provider errors, a rejected key). A
 * model that answers badly is up, so its answer counts as a success here.
 */
@Component
class LlmCircuitBreaker {

    enum State {
        /** Calls go through. */
        CLOSED,
        /** Calls are skipped until the cooldown ends. */
        OPEN,
        /** The cooldown ended and one trial call is in flight; the others are still skipped. */
        HALF_OPEN
    }

    private final Clock clock;
    private final int failureThreshold;
    private final Duration openFor;

    private State state = State.CLOSED;
    private int consecutiveFailures;
    private Instant openedAt = Instant.MIN;

    LlmCircuitBreaker(Clock clock, AgentProperties properties) {
        this.clock = clock;
        this.failureThreshold = properties.circuitBreaker().failureThreshold();
        this.openFor = properties.circuitBreaker().openFor();
    }

    /**
     * Asks to call the LLM. A {@code true} answer must be followed by {@link #recordSuccess()} or
     * {@link #recordFailure()}.
     */
    synchronized boolean tryAcquire() {
        return switch (state) {
            case CLOSED -> true;
            case HALF_OPEN -> false;
            case OPEN -> {
                if (remainingOpen().isPositive()) {
                    yield false;
                }
                state = State.HALF_OPEN;
                yield true;
            }
        };
    }

    synchronized void recordSuccess() {
        state = State.CLOSED;
        consecutiveFailures = 0;
    }

    synchronized void recordFailure() {
        consecutiveFailures++;
        if (state == State.HALF_OPEN || consecutiveFailures >= failureThreshold) {
            state = State.OPEN;
            openedAt = clock.instant();
        }
    }

    synchronized State state() {
        return state;
    }

    synchronized int consecutiveFailures() {
        return consecutiveFailures;
    }

    /** Time left before a trial call is allowed; zero unless the breaker is open. */
    synchronized Duration remainingOpen() {
        if (state != State.OPEN) {
            return Duration.ZERO;
        }
        var left = Duration.between(clock.instant(), openedAt.plus(openFor));
        return left.isNegative() ? Duration.ZERO : left;
    }
}
