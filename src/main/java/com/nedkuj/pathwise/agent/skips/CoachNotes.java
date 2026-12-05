package com.nedkuj.pathwise.agent.skips;

import java.util.List;

/**
 * What Claude adds to a head start, in the person's own terms. The facts it builds on (hours, what
 * to skim, what to focus on) come from the curated rule, never from here.
 *
 * @param carriesOver why what they know carries over, with one concrete example
 * @param differences what is really different and deserves the time
 * @param watchOut a habit from the known skill that will trip them up, or {@code null}
 */
public record CoachNotes(String carriesOver, List<String> differences, String watchOut) {

    public CoachNotes {
        differences = List.copyOf(differences);
    }
}
