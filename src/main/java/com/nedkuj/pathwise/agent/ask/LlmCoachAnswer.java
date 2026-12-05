package com.nedkuj.pathwise.agent.ask;

import java.util.List;

/**
 * The coach's answer exactly as the model gives it, before any checks.
 *
 * @param reply the answer to the person, two to four sentences
 * @param skillId the catalog skill the question is about, or {@code null}
 * @param otherSkill a skill the question is about that is not in the catalog, or empty
 * @param relevance how much that skill matters for the goal
 * @param relatedSkillIds catalog skills the reply ties the answer to
 */
record LlmCoachAnswer(
        String reply, Integer skillId, String otherSkill, Relevance relevance, List<Integer> relatedSkillIds) {
}
