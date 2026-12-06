package com.nedkuj.pathwise.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A goal in the person's own words, such as "Backend developer at a fintech, coming from Kotlin". */
public record GoalTextRequest(
        @Schema(example = "Backend developer at a fintech, coming from Kotlin")
        @NotBlank @Size(max = 500) String text) {
}
