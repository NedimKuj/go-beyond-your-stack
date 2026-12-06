package com.nedkuj.pathwise.profile;

import com.nedkuj.pathwise.skill.Level;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** Body for adding a skill to a goal by hand. */
public record GoalSkillRequest(@Schema(example = "INTERMEDIATE") @NotNull Level level) {
}
