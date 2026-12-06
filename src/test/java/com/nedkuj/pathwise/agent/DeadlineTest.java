package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class DeadlineTest {

    @Test
    void capsATimeoutToTheTimeLeft() {
        var deadline = Deadline.in(Duration.ofSeconds(2));

        assertThat(deadline.cap(Duration.ofSeconds(15))).isLessThanOrEqualTo(Duration.ofSeconds(2));
        assertThat(deadline.cap(Duration.ofMillis(100))).isEqualTo(Duration.ofMillis(100));
        assertThat(deadline.passed()).isFalse();
    }

    @Test
    void aSpentBudgetLeavesNothing() {
        var deadline = Deadline.in(Duration.ZERO);

        assertThat(deadline.passed()).isTrue();
        assertThat(deadline.remaining()).isEqualTo(Duration.ZERO);
        assertThat(deadline.cap(Duration.ofSeconds(15)).isPositive()).isFalse();
    }
}
