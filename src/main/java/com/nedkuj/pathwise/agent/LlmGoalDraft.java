package com.nedkuj.pathwise.agent;

import java.util.List;

/**
 * The LLM's answer, exactly as it comes back and before any checks. Levels stay strings so one bad
 * level drops one skill instead of failing the whole answer.
 */
record LlmGoalDraft(String summary, List<DraftSkill> skills) {

    record DraftSkill(int skillId, String level, String reason) {
    }
}
