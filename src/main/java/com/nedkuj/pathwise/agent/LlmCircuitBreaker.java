package com.nedkuj.pathwise.agent;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Stops calling the LLM after a run of failed tasks, so people get the fallback at once instead of
 * waiting out a timeout on every request while the provider is down. After {@code openFor} it lets
 * one trial call through: success closes it again, failure opens it for another round.
 *
 * <p>Only failures to reach a working model count (timeouts, provider errors, a rejected key). A
 * model that answers badly is up, so its answer counts as a success here.
 */
class LlmCircuitBreaker {

    private final Clock clock;
    private final int failureThreshold;
    private final Duration openFor;

    private CircuitState state = CircuitState.CLOSED;
    private int consecutiveFailures;
    private Instant openedAt = Instant.MIN;

    LlmCircuitBreaker(Clock clock, AgentProperties properties) {
        this.clock = clock;
        this.failureThreshold = properties.circuitBreaker().failureThreshold();
        this.openFor = properties.circuitBreaker().openFor();
    }

    /**
     * Asks to call the LLM. A {@code true} answer must be followed by {@link #recordSuccess()},
     * {@link #recordFailure()} or {@link #release()}.
     */
    synchronized boolean tryAcquire() {
        return switch (state) {
            case CLOSED -> true;
            case HALF_OPEN -> false;
            case OPEN -> {
                if (remainingOpen().isPositive()) {
                    yield false;
                }
                state = CircuitState.HALF_OPEN;
                yield true;
            }
        };
    }

    synchronized void recordSuccess() {
        state = CircuitState.CLOSED;
        consecutiveFailures = 0;
    }

    synchronized void recordFailure() {
        consecutiveFailures++;
        if (state == CircuitState.HALF_OPEN || consecutiveFailures >= failureThreshold) {
            state = CircuitState.OPEN;
            openedAt = clock.instant();
        }
    }

    /**
     * Hands a granted call back unused, for a call that never reached the model, such as one turned
     * away because too many were running. A trial call goes back to waiting for the next caller.
     */
    synchronized void release() {
        if (state == CircuitState.HALF_OPEN) {
            state = CircuitState.OPEN;
        }
    }

    synchronized CircuitState state() {
        return state;
    }

    synchronized int consecutiveFailures() {
        return consecutiveFailures;
    }

    /** Time left before a trial call is allowed; zero unless the breaker is open. */
    synchronized Duration remainingOpen() {
        if (state != CircuitState.OPEN) {
            return Duration.ZERO;
        }
        var left = Duration.between(clock.instant(), openedAt.plus(openFor));
        return left.isNegative() ? Duration.ZERO : left;
    }
}
