package com.nedkuj.pathwise.daily;

import java.time.DayOfWeek;
import java.time.LocalDate;

/** Monday to Friday arithmetic: the routine plans sessions for workdays only. */
final class Workdays {

    private Workdays() {
    }

    static boolean isWorkday(LocalDate day) {
        var dayOfWeek = day.getDayOfWeek();
        return dayOfWeek != DayOfWeek.SATURDAY && dayOfWeek != DayOfWeek.SUNDAY;
    }

    /** Workdays strictly after {@code from} and strictly before {@code to}. */
    static int between(LocalDate from, LocalDate to) {
        int count = 0;
        for (var day = from.plusDays(1); day.isBefore(to); day = day.plusDays(1)) {
            if (isWorkday(day)) {
                count++;
            }
        }
        return count;
    }

    /** {@code day} itself if it is a workday, otherwise the Monday after. */
    static LocalDate onOrAfter(LocalDate day) {
        var candidate = day;
        while (!isWorkday(candidate)) {
            candidate = candidate.plusDays(1);
        }
        return candidate;
    }

    /** The {@code n}th workday counting from {@code start}, which counts as the first if it is one. */
    static LocalDate nth(LocalDate start, int n) {
        var day = onOrAfter(start);
        for (int i = 1; i < n; i++) {
            day = onOrAfter(day.plusDays(1));
        }
        return day;
    }
}
