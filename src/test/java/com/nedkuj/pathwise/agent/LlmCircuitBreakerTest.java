package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.agent.LlmCircuitBreaker.State;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class LlmCircuitBreakerTest {

    private final MutableClock clock = new MutableClock();
    private final LlmCircuitBreaker breaker = new LlmCircuitBreaker(clock, AgentPropertiesFixture.properties(true, true));

    @Test
    void staysClosedBelowTheThreshold() {
        failTimes(2);

        assertThat(breaker.state()).isEqualTo(State.CLOSED);
        assertThat(breaker.tryAcquire()).isTrue();
    }

    @Test
    void opensAtTheThresholdAndSkipsCallsUntilTheCooldownEnds() {
        failTimes(3);

        assertThat(breaker.state()).isEqualTo(State.OPEN);
        assertThat(breaker.tryAcquire()).isFalse();
        assertThat(breaker.remainingOpen()).isEqualTo(Duration.ofSeconds(60));

        clock.advance(Duration.ofSeconds(59));
        assertThat(breaker.tryAcquire()).isFalse();
        assertThat(breaker.remainingOpen()).isEqualTo(Duration.ofSeconds(1));
    }

    @Test
    void letsOneTrialThroughAfterTheCooldownAndClosesWhenItSucceeds() {
        failTimes(3);
        clock.advance(Duration.ofSeconds(60));

        assertThat(breaker.tryAcquire()).isTrue();
        assertThat(breaker.state()).isEqualTo(State.HALF_OPEN);
        assertThat(breaker.tryAcquire()).as("a second caller during the trial").isFalse();

        breaker.recordSuccess();
        assertThat(breaker.state()).isEqualTo(State.CLOSED);
        assertThat(breaker.consecutiveFailures()).isZero();
        assertThat(breaker.tryAcquire()).isTrue();
    }

    @Test
    void reopensForAFullCooldownWhenTheTrialFails() {
        failTimes(3);
        clock.advance(Duration.ofSeconds(61));
        assertThat(breaker.tryAcquire()).isTrue();

        breaker.recordFailure();

        assertThat(breaker.state()).isEqualTo(State.OPEN);
        assertThat(breaker.remainingOpen()).isEqualTo(Duration.ofSeconds(60));
    }

    @Test
    void aSuccessResetsTheRunOfFailures() {
        failTimes(2);
        breaker.recordSuccess();
        failTimes(2);

        assertThat(breaker.state()).isEqualTo(State.CLOSED);
    }

    private void failTimes(int times) {
        for (int i = 0; i < times; i++) {
            assertThat(breaker.tryAcquire()).isTrue();
            breaker.recordFailure();
        }
    }
}
