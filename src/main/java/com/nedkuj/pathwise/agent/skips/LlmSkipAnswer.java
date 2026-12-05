package com.nedkuj.pathwise.agent.skips;

import java.util.List;

/** The LLM's notes on a person's head starts, before any checks. */
record LlmSkipAnswer(List<Explained> skills) {

    /**
     * @param skillId the skill made quicker, as given in the input
     * @param focusNotes one note per focus topic of that skill, in the order given
     * @param watchOut one habit from the known skill that will trip them up, or empty
     */
    record Explained(int skillId, List<String> focusNotes, String watchOut) {
    }
}
