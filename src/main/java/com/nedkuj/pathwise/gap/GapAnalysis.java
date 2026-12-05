package com.nedkuj.pathwise.gap;

import java.util.List;
import java.util.UUID;

/**
 * What stands between a profile and its goal.
 *
 * @param totalHours hours for the missing skills, after head starts
 * @param headStarts every skill made quicker or skippable by what the person already knows
 * @param hoursSaved hours the head starts take off in total
 */
public record GapAnalysis(
        UUID profileId,
        List<GapItem> missing,
        List<CoveredSkill> covered,
        int totalHours,
        List<HeadStart> headStarts,
        int hoursSaved) {

    public GapAnalysis {
        missing = List.copyOf(missing);
        covered = List.copyOf(covered);
        headStarts = List.copyOf(headStarts);
    }

    /** Skills the person can leave out entirely. */
    public List<HeadStart> skipped() {
        return headStarts.stream().filter(HeadStart::skipped).toList();
    }
}
