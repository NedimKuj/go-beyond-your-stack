package com.nedkuj.pathwise.agent.recovery;

import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillRef;

/**
 * One change a recovery plan proposes.
 *
 * @param from the level the goal aims for now
 * @param to the lower level to aim for instead; {@code null} when the skill is dropped
 * @param why one sentence on why this is the one to give up
 */
public record RecoveryAction(SkillRef skill, RecoveryKind kind, Level from, Level to, String why) {
}
