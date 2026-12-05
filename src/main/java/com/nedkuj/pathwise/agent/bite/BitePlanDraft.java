package com.nedkuj.pathwise.agent.bite;

import java.util.List;

/** A checked plan for the session, before it is labelled with who wrote it. */
record BitePlanDraft(String goal, List<BitePlanStep> steps, String doneWhen) {

    BitePlanDraft {
        steps = List.copyOf(steps);
    }
}
