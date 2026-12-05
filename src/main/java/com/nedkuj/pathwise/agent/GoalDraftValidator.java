package com.nedkuj.pathwise.agent;

import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Checks an LLM answer against the skill graph. Unknown skills and bad levels are dropped one by one
 * and reported; the answer is rejected only when nothing usable is left.
 */
@Component
class GoalDraftValidator {

    private static final int MAX_REASON_LENGTH = 160;
    private static final int MAX_SUMMARY_LENGTH = 240;

    private final SkillGraph graph;
    private final AgentProperties properties;

    GoalDraftValidator(SkillGraph graph, AgentProperties properties) {
        this.graph = graph;
        this.properties = properties;
    }

    /** @throws InvalidLlmOutputException if no skill in the draft survives the checks */
    SkillSelection validate(LlmGoalDraft draft) {
        var notices = new ArrayList<String>();
        Map<Integer, SuggestedSkill> kept = new LinkedHashMap<>();

        for (var drafted : draft.skills()) {
            if (drafted == null) {
                continue;
            }
            var skill = graph.find(drafted.skillId());
            if (skill.isEmpty()) {
                notices.add("Dropped skill id %d from the LLM answer: it is not in the skill graph."
                        .formatted(drafted.skillId()));
                continue;
            }
            var name = skill.get().name();
            var level = parseLevel(drafted.level());
            if (level == null) {
                notices.add("Dropped %s from the LLM answer: '%s' is not a level.".formatted(name, drafted.level()));
                continue;
            }
            var previous = kept.get(drafted.skillId());
            if (previous == null || level.isAtLeast(previous.level())) {
                kept.put(drafted.skillId(), new SuggestedSkill(drafted.skillId(), name, level, reason(drafted.reason())));
            }
        }

        if (kept.isEmpty()) {
            throw new InvalidLlmOutputException("none of its skills are in the skill graph");
        }
        var skills = new ArrayList<>(kept.values());
        if (skills.size() > properties.maxSkills()) {
            notices.add("Kept the first %d of %d skills from the LLM answer."
                    .formatted(properties.maxSkills(), skills.size()));
            skills = new ArrayList<>(skills.subList(0, properties.maxSkills()));
        }
        var summary = draft.summary() == null || draft.summary().isBlank()
                ? "Mapped your goal to %d skills.".formatted(skills.size())
                : shorten(draft.summary().strip(), MAX_SUMMARY_LENGTH);
        return new SkillSelection(summary, skills, notices);
    }

    /** Returns {@code null} for anything that is not a level we can work towards. */
    private static Level parseLevel(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            var level = Level.valueOf(raw.strip().toUpperCase(Locale.ROOT));
            return level == Level.NONE ? null : level;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String reason(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Suggested by the LLM";
        }
        return shorten(raw.strip(), MAX_REASON_LENGTH);
    }

    /** Caps model-written text, so an answer cannot flood the page whatever the goal asked for. */
    private static String shorten(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }
}
