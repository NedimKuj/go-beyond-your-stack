package com.nedkuj.pathwise.gap;

import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;

/**
 * A skill the person still has to learn or improve.
 *
 * @param prerequisites other missing skills to learn before this one
 */
public record GapItem(
        SkillRef skill,
        Level currentLevel,
        Level targetLevel,
        GapReason reason,
        int estimatedHours,
        List<SkillRef> prerequisites) {

    public GapItem {
        prerequisites = List.copyOf(prerequisites);
    }
}
