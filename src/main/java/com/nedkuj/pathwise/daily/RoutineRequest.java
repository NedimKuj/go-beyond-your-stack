package com.nedkuj.pathwise.daily;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Body for starting or changing the daily routine. */
public record RoutineRequest(@Schema(example = "25") @Min(5) @Max(120) int minutesPerDay) {
}
