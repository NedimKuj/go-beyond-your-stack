package com.nedkuj.pathwise.profile;

import com.nedkuj.pathwise.goal.Goal;
import com.nedkuj.pathwise.skill.Level;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A person's skill profile: what they know, what they want, and how many hours a week they can
 * spend getting there.
 */
public record Profile(
        UUID id,
        String name,
        int yearsOfExperience,
        List<SkillLevel> skills,
        Goal goal,
        GoalAdjustments adjustments,
        int hoursPerWeek) {

    public Profile {
        skills = List.copyOf(skills);
    }

    public Level levelOf(int skillId) {
        return skills.stream()
                .filter(skill -> skill.skillId() == skillId)
                .map(SkillLevel::level)
                .findFirst()
                .orElse(Level.NONE);
    }

    /** Raises a skill to {@code level}, keeping any years already recorded. Never lowers it. */
    public Profile withSkillRaisedTo(int skillId, Level level) {
        var updated = new ArrayList<SkillLevel>();
        boolean found = false;
        for (var skill : skills) {
            if (skill.skillId() == skillId) {
                updated.add(new SkillLevel(skillId, Level.max(skill.level(), level), skill.years()));
                found = true;
            } else {
                updated.add(skill);
            }
        }
        if (!found) {
            updated.add(new SkillLevel(skillId, level, 0));
        }
        return new Profile(id, name, yearsOfExperience, updated, goal, adjustments, hoursPerWeek);
    }

    public Profile withAdjustments(GoalAdjustments newAdjustments) {
        return new Profile(id, name, yearsOfExperience, skills, goal, newAdjustments, hoursPerWeek);
    }
}
