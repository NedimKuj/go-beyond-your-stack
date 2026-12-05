package com.nedkuj.pathwise.agent.ask;

import com.nedkuj.pathwise.skill.SkillRef;

/**
 * What the code knows about one catalog skill for one person, in a sentence the coach can quote.
 *
 * @param detail why the skill is or is not on the path, written from the gap analysis
 */
public record SkillFact(SkillRef skill, SkillStanding standing, String detail) {
}
