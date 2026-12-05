package com.nedkuj.pathwise.agent.skips;

import com.nedkuj.pathwise.gap.HeadStart;
import java.util.List;

/**
 * One head start: the facts from the curated rule, and what Claude adds to them.
 *
 * @param headStart what the code knows: the skill, what it comes from, the hours and the skim and focus lists
 * @param coachNotes Claude's explanation in the person's terms, or {@code null} when Claude could not answer
 */
public record SkipExplanation(HeadStart headStart, CoachNotes coachNotes) {

    /** The facts alone, for when Claude has not answered or could not. */
    public static List<SkipExplanation> factsOnly(List<HeadStart> headStarts) {
        return headStarts.stream().map(headStart -> new SkipExplanation(headStart, null)).toList();
    }

    public boolean hasCoachNotes() {
        return coachNotes != null;
    }
}
