package com.nedkuj.pathwise.gap;

import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillRef;

/** A skill the goal needs that the person already has at the level needed. */
public record CoveredSkill(SkillRef skill, Level currentLevel, Level targetLevel) {
}
