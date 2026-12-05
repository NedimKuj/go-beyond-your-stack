package com.nedkuj.pathwise.agent.skips;

import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;

/**
 * Why one head start applies to this person, and what is new for them.
 *
 * @param skill the skill made quicker or skippable
 * @param from the skill they already know
 * @param carriesOver why what they know carries over
 * @param differences what is really different and deserves the time
 * @param watchOut a habit from {@code from} that will trip them up, or {@code null}
 */
public record SkipExplanation(
        SkillRef skill,
        SkillRef from,
        int hoursSaved,
        boolean skipped,
        String carriesOver,
        List<String> differences,
        String watchOut) {

    public SkipExplanation {
        differences = List.copyOf(differences);
    }
}
