package com.nedkuj.pathwise.daily;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Body for starting or changing the daily routine. */
public record RoutineRequest(@Min(5) @Max(120) int minutesPerDay) {
}
