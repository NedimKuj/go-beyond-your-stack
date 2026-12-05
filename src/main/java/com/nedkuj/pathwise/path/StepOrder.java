package com.nedkuj.pathwise.path;

import java.time.Instant;
import java.util.List;

/**
 * The order a person chose for their remaining steps. Kept on the plan, so a replan after a profile
 * change follows it as far as the new steps' prerequisites allow.
 *
 * @param skillIds the steps' skill ids, first to learn first
 */
public record StepOrder(List<Integer> skillIds, Instant at) {

    public StepOrder {
        skillIds = List.copyOf(skillIds);
    }
}
