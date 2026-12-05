package com.nedkuj.pathwise.gap;

import com.nedkuj.pathwise.skill.Level;
import java.util.List;

/**
 * A curated rule that knowing one skill makes another quicker to learn, for example Kotlin before
 * Java.
 *
 * @param from the skill the person already knows
 * @param minLevel how well they must know it for the rule to apply
 * @param to the skill that gets quicker
 * @param startsAt the level of {@code to} the person can treat as already reached
 * @param savesPercent share of the remaining effort above {@code startsAt} that the knowledge saves
 * @param why one or two sentences on why the knowledge carries over
 * @param skip topics the person can skip
 * @param focus topics that are new and deserve the time
 */
public record HeadStartRule(
        int from,
        Level minLevel,
        int to,
        Level startsAt,
        int savesPercent,
        String why,
        List<String> skip,
        List<String> focus) {

    public HeadStartRule {
        skip = List.copyOf(skip);
        focus = List.copyOf(focus);
    }
}
