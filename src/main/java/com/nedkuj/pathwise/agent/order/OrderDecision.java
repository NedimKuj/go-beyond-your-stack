package com.nedkuj.pathwise.agent.order;

import com.nedkuj.pathwise.path.PathStep;
import java.util.List;

/** A checked answer to a push-back on the order: the steps in the order proposed, and what to say. */
record OrderDecision(List<PathStep> proposed, String reply) {

    OrderDecision {
        proposed = List.copyOf(proposed);
    }
}
