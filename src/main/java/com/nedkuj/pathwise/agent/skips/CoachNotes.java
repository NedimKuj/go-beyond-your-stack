package com.nedkuj.pathwise.agent.skips;

import java.util.List;

/**
 * What the AI coach adds to a head start's facts. It never restates them: it explains each topic
 * the curated rule says to spend the time on, in the person's own terms, and names one habit that
 * will trip them up.
 *
 * @param focusNotes one note per topic of the rule's focus list, in the same order
 * @param watchOut a habit from the known skill that will trip them up, or {@code null}
 */
public record CoachNotes(List<String> focusNotes, String watchOut) {

    public CoachNotes {
        focusNotes = List.copyOf(focusNotes);
    }
}
