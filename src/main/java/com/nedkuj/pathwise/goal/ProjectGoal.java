package com.nedkuj.pathwise.goal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Build a specific project, described in words, with the skills it needs. */
public record ProjectGoal(
        @NotBlank @Size(max = 500) String description,
        @NotEmpty List<@Valid Requirement> requirements) implements Goal {

    public ProjectGoal {
        requirements = List.copyOf(requirements);
    }
}
