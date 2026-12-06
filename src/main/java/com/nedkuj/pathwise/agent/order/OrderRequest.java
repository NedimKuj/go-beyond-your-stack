package com.nedkuj.pathwise.agent.order;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A push-back on the step order, in the person's own words, such as "I want Docker before Spring". */
public record OrderRequest(@Schema(example = "I want Docker before Spring") @NotBlank @Size(max = 500) String message) {
}
