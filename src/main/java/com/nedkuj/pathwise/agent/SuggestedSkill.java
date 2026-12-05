package com.nedkuj.pathwise.agent;

import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.skill.Level;

/** A skill picked for a free-text goal, with the level it needs and a short reason. */
public record SuggestedSkill(int skillId, String name, Level level, String reason) {

    Requirement requirement() {
        return new Requirement(skillId, level);
    }
}
