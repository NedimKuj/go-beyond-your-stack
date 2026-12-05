package com.nedkuj.pathwise.goal;

import jakarta.validation.constraints.NotBlank;

/** Become a role described by one of the {@link RoleTemplate}s, such as {@code java-backend}. */
public record RoleGoal(@NotBlank String roleId) implements Goal {
}
