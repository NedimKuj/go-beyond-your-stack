package com.nedkuj.pathwise.gap;

import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The curated head-start rules, checked against the skill graph at startup and looked up by target skill. */
public final class HeadStartRules {

    private final Map<Integer, List<HeadStartRule>> byTarget;

    public HeadStartRules(Collection<HeadStartRule> rules, SkillGraph graph) {
        for (var rule : rules) {
            graph.requireKnown(rule.from());
            graph.requireKnown(rule.to());
            if (rule.from() == rule.to()) {
                throw new IllegalArgumentException("Head start from skill %d to itself".formatted(rule.from()));
            }
            if (rule.savesPercent() < 0 || rule.savesPercent() > 90) {
                throw new IllegalArgumentException(
                        "Head start %d -> %d saves %d%%, allowed 0 to 90"
                                .formatted(rule.from(), rule.to(), rule.savesPercent()));
            }
        }
        this.byTarget = rules.stream().collect(Collectors.groupingBy(HeadStartRule::to, Collectors.toUnmodifiableList()));
    }

    public static HeadStartRules none(SkillGraph graph) {
        return new HeadStartRules(List.of(), graph);
    }

    /** Rules that can make {@code skillId} quicker to learn. */
    public List<HeadStartRule> into(int skillId) {
        return byTarget.getOrDefault(skillId, List.of());
    }
}
