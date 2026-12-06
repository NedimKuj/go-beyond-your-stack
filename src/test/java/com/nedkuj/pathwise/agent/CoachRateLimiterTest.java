package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class CoachRateLimiterTest {

    private final MutableClock clock = new MutableClock();
    private final CoachRateLimiter limiter =
            new CoachRateLimiter(clock, AgentPropertiesFixture.builder().requestsPerMinute(2).build());

    @Test
    void letsAProfileAskUpToTheLimitInAMinute() {
        limiter.acquire("ana");
        limiter.acquire("ana");

        assertThatExceptionOfType(CoachRateLimitedException.class)
                .isThrownBy(() -> limiter.acquire("ana"))
                .satisfies(limited -> {
                    assertThat(limited.retryAfter()).isEqualTo(Duration.ofMinutes(1));
                    assertThat(limited.retryAfterSeconds()).isEqualTo(60);
                    assertThat(limited).hasMessageContaining("at most 2 questions a minute");
                });
    }

    @Test
    void saysHowLongIsLeftInTheMinute() {
        limiter.acquire("ana");
        limiter.acquire("ana");
        clock.advance(Duration.ofMillis(45_500));

        assertThatExceptionOfType(CoachRateLimitedException.class)
                .isThrownBy(() -> limiter.acquire("ana"))
                .satisfies(limited -> assertThat(limited.retryAfterSeconds()).isEqualTo(15));
    }

    @Test
    void startsAFreshMinuteOnceTheLastOneEnds() {
        limiter.acquire("ana");
        limiter.acquire("ana");
        clock.advance(Duration.ofMinutes(1));

        assertThatCode(() -> limiter.acquire("ana")).doesNotThrowAnyException();
    }

    @Test
    void eachProfileHasItsOwnLimit() {
        limiter.acquire("ana");
        limiter.acquire("ana");

        assertThatCode(() -> limiter.acquire("ben")).doesNotThrowAnyException();
    }

    @Test
    void zeroTurnsTheLimitOff() {
        var unlimited = new CoachRateLimiter(clock, AgentPropertiesFixture.builder().requestsPerMinute(0).build());

        assertThatCode(() -> {
            for (int i = 0; i < 1_000; i++) {
                unlimited.acquire("ana");
            }
        }).doesNotThrowAnyException();
    }
}
