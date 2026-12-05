package com.nedkuj.pathwise.agent.quiz;

import java.util.UUID;

/** No open check-in with this id: it was answered already, expired, or belongs to another profile. */
public class QuizNotFoundException extends RuntimeException {

    QuizNotFoundException(UUID quizId) {
        super("No open check-in %s. It may have been answered already or expired; start a new one.".formatted(quizId));
    }
}
