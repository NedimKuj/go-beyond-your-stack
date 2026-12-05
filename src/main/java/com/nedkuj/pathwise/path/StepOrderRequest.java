package com.nedkuj.pathwise.path;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** A new order for the remaining steps: every remaining step's skill id once, first to learn first. */
public record StepOrderRequest(@NotEmpty List<@NotNull Integer> skillIds) {
}
