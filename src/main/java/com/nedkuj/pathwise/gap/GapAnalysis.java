package com.nedkuj.pathwise.gap;

import java.util.List;
import java.util.UUID;

/** What stands between a profile and its goal. */
public record GapAnalysis(UUID profileId, List<GapItem> missing, List<CoveredSkill> covered, int totalHours) {

    public GapAnalysis {
        missing = List.copyOf(missing);
        covered = List.copyOf(covered);
    }
}
