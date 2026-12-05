package com.nedkuj.pathwise.skill;

import java.util.List;

/**
 * A node of the skill graph.
 *
 * @param parentId the taxonomy category from {@code skills.json}, or {@code null} for a root; it is
 *     not a prerequisite
 * @param baseHours hours to go from {@link Level#NONE} to {@link Level#BEGINNER}
 * @param prerequisiteIds skills to learn before this one
 */
public record Skill(int id, String name, Integer parentId, int baseHours, List<Integer> prerequisiteIds) {

    public Skill {
        prerequisiteIds = List.copyOf(prerequisiteIds);
    }

    public SkillRef ref() {
        return new SkillRef(id, name);
    }
}
