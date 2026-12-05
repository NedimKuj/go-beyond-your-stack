package com.nedkuj.pathwise.profile;

import com.nedkuj.pathwise.skill.Level;
import jakarta.validation.constraints.NotNull;

/** Body for adding a skill to a goal by hand. */
public record GoalSkillRequest(@NotNull Level level) {
}
