package com.nedkuj.pathwise.daily;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class WorkdaysTest {

    private static final LocalDate FRIDAY = LocalDate.of(2026, 12, 11);
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 14);

    @Test
    void weekendsAreNotMissedDays() {
        assertThat(Workdays.between(FRIDAY, MONDAY)).isZero();
        assertThat(Workdays.between(FRIDAY, MONDAY.plusDays(2))).isEqualTo(2);
    }

    @Test
    void sessionsSkipTheWeekend() {
        assertThat(Workdays.onOrAfter(FRIDAY.plusDays(1))).isEqualTo(MONDAY);
        assertThat(Workdays.nth(FRIDAY, 1)).isEqualTo(FRIDAY);
        assertThat(Workdays.nth(FRIDAY, 2)).isEqualTo(MONDAY);
        assertThat(Workdays.nth(MONDAY, 5)).isEqualTo(MONDAY.plusDays(4));
    }

    @Test
    void minutesADayBecomeWholeHoursAWeek() {
        assertThat(DailyRoutineService.hoursPerWeek(10)).isEqualTo(1);
        assertThat(DailyRoutineService.hoursPerWeek(25)).isEqualTo(2);
        assertThat(DailyRoutineService.hoursPerWeek(60)).isEqualTo(5);
    }
}
