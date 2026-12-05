package com.nedkuj.pathwise.goal;

import com.nedkuj.pathwise.skill.Level;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Pick up a new stack, named by its main skill; its prerequisites follow from the graph. */
public record StackGoal(@Positive int skillId, @NotNull Level level) implements Goal {
}
