package com.nedkuj.pathwise.agent.ask;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A question for the coach, such as "What about Kafka?". */
public record QuestionRequest(@NotBlank @Size(max = 300) String question) {
}
