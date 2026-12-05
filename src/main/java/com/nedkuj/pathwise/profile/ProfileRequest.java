package com.nedkuj.pathwise.profile;

import com.nedkuj.pathwise.goal.Goal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Body for creating or replacing a profile.
 *
 * @param hoursPerWeek the time budget; when left out, {@code pathwise.default-hours-per-week} applies
 */
public record ProfileRequest(
        @NotBlank @Size(max = 80) String name,
        @PositiveOrZero @Max(60) int yearsOfExperience,
        @NotNull List<@Valid @NotNull SkillLevel> skills,
        @NotNull @Valid Goal goal,
        @Min(1) @Max(80) Integer hoursPerWeek) {
}
