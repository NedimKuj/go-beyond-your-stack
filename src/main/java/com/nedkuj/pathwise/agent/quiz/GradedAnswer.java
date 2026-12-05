package com.nedkuj.pathwise.agent.quiz;

/** One answer with its verdict and a line of feedback. */
public record GradedAnswer(String question, String answer, Verdict verdict, String feedback) {
}
