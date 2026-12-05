package com.nedkuj.pathwise.path;

import com.nedkuj.pathwise.skill.SkillRef;
import java.time.Instant;
import java.util.List;

/**
 * How the remaining path changed after the profile or goal changed.
 *
 * @param added steps that are new
 * @param dropped steps no longer needed
 * @param retargeted steps still there, but aiming for a different level
 */
public record PathChange(
        String cause,
        Instant at,
        List<SkillRef> added,
        List<SkillRef> dropped,
        List<SkillRef> retargeted,
        int remainingHoursBefore,
        int remainingHoursAfter,
        int weeksBefore,
        int weeksAfter) {

    public PathChange {
        added = List.copyOf(added);
        dropped = List.copyOf(dropped);
        retargeted = List.copyOf(retargeted);
    }

    public boolean changesSteps() {
        return !added.isEmpty() || !dropped.isEmpty() || !retargeted.isEmpty();
    }

    public boolean changesTime() {
        return remainingHoursBefore != remainingHoursAfter || weeksBefore != weeksAfter;
    }
}
