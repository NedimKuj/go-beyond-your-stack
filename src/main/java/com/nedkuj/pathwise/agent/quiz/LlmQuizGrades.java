package com.nedkuj.pathwise.agent.quiz;

import java.util.List;

/** The LLM's grades for a check-in, before any checks. */
record LlmQuizGrades(List<Grade> grades) {

    /**
     * @param number the question's number, from 1
     * @param verdict CORRECT, PARTLY or MISSED
     * @param feedback one sentence for the person
     */
    record Grade(int number, String verdict, String feedback) {
    }
}
