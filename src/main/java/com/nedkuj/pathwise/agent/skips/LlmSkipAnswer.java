package com.nedkuj.pathwise.agent.skips;

import java.util.List;

/** The LLM's explanations of a person's head starts, before any checks. */
record LlmSkipAnswer(List<Explained> skills) {

    /**
     * @param skillId the skill made quicker, as given in the input
     * @param carriesOver why what they know carries over, in their terms
     * @param differences what is really different, one short point each
     * @param watchOut one habit from the known skill that will trip them up, or empty
     */
    record Explained(int skillId, String carriesOver, List<String> differences, String watchOut) {
    }
}
