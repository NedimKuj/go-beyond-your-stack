package com.nedkuj.pathwise.agent.skips;

import com.nedkuj.pathwise.agent.Provenance;
import java.util.List;

/**
 * Every head start of a profile: the facts, with Claude's notes added when it could write them.
 *
 * @param provenance whether Claude added notes, and why not when it did not
 */
public record SkipExplanations(List<SkipExplanation> explanations, Provenance provenance) {

    public SkipExplanations {
        explanations = List.copyOf(explanations);
    }

    /** Hours the head starts take off the estimate in total. */
    public int hoursSaved() {
        return explanations.stream().mapToInt(explanation -> explanation.headStart().hoursSaved()).sum();
    }
}
