package com.nedkuj.pathwise.agent.quiz;

import java.util.List;

/** The LLM's check-in questions, before any checks. */
record LlmQuizQuestions(List<Drafted> questions) {

    /** @param keyPoints what a good answer mentions, one short phrase each */
    record Drafted(String question, List<String> keyPoints) {
    }
}
