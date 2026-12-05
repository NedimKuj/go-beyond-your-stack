package com.nedkuj.pathwise.agent.recovery;

import java.util.List;

/** The LLM's recovery plan, before any checks. */
record LlmRecoveryAnswer(List<Proposed> actions, String message) {

    /**
     * @param action DROP or LOWER
     * @param level for LOWER, the level to aim for instead
     */
    record Proposed(int skillId, String action, String level, String why) {
    }
}
