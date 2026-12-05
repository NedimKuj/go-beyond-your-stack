package com.nedkuj.pathwise.agent.skips;

import com.nedkuj.pathwise.agent.Provenance;
import java.util.List;

/**
 * Every head start of a profile, explained for that person.
 *
 * @param provenance whether Claude or the curated rules wrote the explanations, and why
 */
public record SkipExplanations(List<SkipExplanation> explanations, Provenance provenance) {

    public SkipExplanations {
        explanations = List.copyOf(explanations);
    }
}
