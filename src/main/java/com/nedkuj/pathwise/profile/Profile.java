package com.nedkuj.pathwise.profile;

import com.nedkuj.pathwise.goal.Goal;
import com.nedkuj.pathwise.skill.Level;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.MappedCollection;

/**
 * A person's skill profile: what they know, what they want, and how many hours a week they can
 * spend getting there. Stored as an aggregate: the profile row, its skill rows, and the goal and
 * adjustments as JSON columns.
 *
 * @param id assigned on first save
 */
public record Profile(
        @Id UUID id,
        String name,
        int yearsOfExperience,
        @MappedCollection(idColumn = "profile_id", keyColumn = "position") List<SkillLevel> skills,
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

    Profile withId(UUID newId) {
        return new Profile(newId, name, yearsOfExperience, skills, goal, adjustments, hoursPerWeek);
    }

    /** Sets a new goal. Hand-made adjustments belonged to the old goal, so they are cleared. */
    public Profile withGoal(Goal newGoal) {
        return new Profile(id, name, yearsOfExperience, skills, newGoal, GoalAdjustments.none(), hoursPerWeek);
    }

    public Profile withHoursPerWeek(int newHoursPerWeek) {
        return new Profile(id, name, yearsOfExperience, skills, goal, adjustments, newHoursPerWeek);
    }

    public Profile withAdjustments(GoalAdjustments newAdjustments) {
        return new Profile(id, name, yearsOfExperience, skills, goal, newAdjustments, hoursPerWeek);
    }
}
