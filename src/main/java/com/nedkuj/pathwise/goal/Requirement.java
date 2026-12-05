package com.nedkuj.pathwise.goal;

import com.nedkuj.pathwise.skill.Level;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** A skill a goal needs, and the level it needs it at. */
public record Requirement(@Positive int skillId, @NotNull Level level) {
}
