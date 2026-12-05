package com.nedkuj.pathwise.agent.bite;

import com.nedkuj.pathwise.agent.Provenance;
import java.util.List;

/**
 * Today's bite turned into a concrete plan for the session.
 *
 * @param skill the skill the session is for
 * @param lesson the chapter or project the session works on
 * @param goal one sentence on what the person will have by the end
 * @param steps the session's parts, with minutes each; they add up to the session's length at most
 * @param doneWhen an outcome the person can check themselves before logging the bite
 * @param provenance whether Claude or the lesson plan's own task wrote it, and why
 */
public record BitePlan(
        String skill,
        String lesson,
        int minutes,
        String goal,
        List<BitePlanStep> steps,
        String doneWhen,
        Provenance provenance) {

    public BitePlan {
        steps = List.copyOf(steps);
    }
}
