package com.nedkuj.pathwise.profile;

import com.nedkuj.pathwise.skill.Level;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

/** A skill someone has, how well, and for how many years. */
public record SkillLevel(@Positive int skillId, @NotNull Level level, @PositiveOrZero @Max(60) int years) {
}
