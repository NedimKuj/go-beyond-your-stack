package com.nedkuj.pathwise.gap;

import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;

/**
 * Time a person saves on a skill because they already know a related one.
 *
 * @param from the skill they already know, and {@code fromLevel} how well
 * @param hoursSaved hours taken off the plain estimate
 * @param hoursLeft hours still needed; zero when the skill can be skipped entirely
 * @param skipped whether the whole step can be skipped
 */
public record HeadStart(
        SkillRef skill,
        SkillRef from,
        Level fromLevel,
        int hoursSaved,
        int hoursLeft,
        boolean skipped,
        String why,
        List<String> skip,
        List<String> focus) {

    public HeadStart {
        skip = List.copyOf(skip);
        focus = List.copyOf(focus);
    }
}
