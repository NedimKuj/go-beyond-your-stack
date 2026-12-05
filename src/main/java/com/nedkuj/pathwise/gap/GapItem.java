package com.nedkuj.pathwise.gap;

import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;

/**
 * A skill the person still has to learn or improve.
 *
 * @param estimatedHours hours still needed, after any head start
 * @param prerequisites other missing skills to learn before this one
 * @param headStart what the person already knows that makes this quicker, or {@code null}
 */
public record GapItem(
        SkillRef skill,
        Level currentLevel,
        Level targetLevel,
        GapReason reason,
        int estimatedHours,
        List<SkillRef> prerequisites,
        HeadStart headStart) {

    public GapItem {
        prerequisites = List.copyOf(prerequisites);
    }
}
