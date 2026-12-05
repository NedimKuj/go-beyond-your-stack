package com.nedkuj.pathwise.agent.quiz;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** The person's answers to a check-in, in question order. Blank answers count as missed. */
public record QuizAnswers(@NotNull @Size(min = 1, max = 5) List<@NotNull @Size(max = 1000) String> answers) {
}
