package com.nedkuj.pathwise.agent.quiz;

import java.util.List;

/**
 * One check-in question, with what a good answer covers. The key points stay on the server; the
 * person only sees the question.
 */
record QuizQuestion(String text, List<String> keyPoints) {

    QuizQuestion {
        keyPoints = List.copyOf(keyPoints);
    }
}
