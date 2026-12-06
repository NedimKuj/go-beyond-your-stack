package com.nedkuj.pathwise.agent.ask;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A question for the coach, such as "What about Kafka?". */
public record QuestionRequest(@Schema(example = "What about Kafka?") @NotBlank @Size(max = 300) String question) {
}
