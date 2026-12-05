package com.nedkuj.pathwise.agent.ask;

import com.nedkuj.pathwise.gap.GapAnalysis;
import com.nedkuj.pathwise.gap.GapItem;
import com.nedkuj.pathwise.gap.HeadStart;
import com.nedkuj.pathwise.profile.Profile;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillGraph;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * The ground truth the coach answers from: a person's profile and the gap analysis of their goal.
 * Every sentence here is worked out by code, so the coach can explain the path but never change it.
 */
public record PathFacts(Profile profile, GapAnalysis gap, SkillGraph graph) {

    /** Where {@code skill} stands for this person, and why, in one or two sentences. */
    public SkillFact about(SkillRef skill) {
        int id = skill.id();
        var missing = gap.missing().stream().filter(item -> item.skill().id() == id).findFirst();
        if (missing.isPresent()) {
            return new SkillFact(skill, SkillStanding.ON_PATH, onPath(missing.get()));
        }
        var skipped = gap.skipped().stream().filter(headStart -> headStart.skill().id() == id).findFirst();
        if (skipped.isPresent()) {
            var headStart = skipped.get();
            return new SkillFact(skill, SkillStanding.SKIPPED, "Your goal asks for %s, but you can skip the step thanks to %s. %s"
                    .formatted(skill.name(), headStart.from().name(), headStart.why()));
        }
        var covered = gap.covered().stream().filter(item -> item.skill().id() == id).findFirst();
        if (covered.isPresent()) {
            return new SkillFact(skill, SkillStanding.COVERED,
                    "Your goal asks for %s at %s, and you already have it at %s, so it is covered."
                            .formatted(skill.name(), name(covered.get().targetLevel()),
                                    name(covered.get().currentLevel())));
        }
        if (profile.adjustments().isRemoved(id)) {
            return new SkillFact(skill, SkillStanding.REMOVED,
                    "Your goal asked for %s, and you removed it, so it is off the path. You can add it back on the gap page."
                            .formatted(skill.name()));
        }
        var level = profile.levelOf(id);
        if (level != Level.NONE) {
            return new SkillFact(skill, SkillStanding.KNOWN,
                    "You know %s at %s. Your goal does not ask for it, so it is not on the path."
                            .formatted(skill.name(), name(level)));
        }
        return new SkillFact(skill, SkillStanding.NOT_NEEDED,
                "%s is not on your path: your goal does not ask for it and nothing on the path builds on it.%s"
                        .formatted(skill.name(), buildsOn(id)));
    }

    /** The whole picture, one fact a line, for the coach's prompt. */
    public String summary() {
        var lines = new ArrayList<String>();
        lines.add("Years in tech: %d. Time: %d hours a week.".formatted(profile.yearsOfExperience(), profile.hoursPerWeek()));
        lines.add("Knows: " + (profile.skills().isEmpty() ? "nothing yet" : profile.skills().stream()
                .map(known -> "%s (%s)".formatted(graph.get(known.skillId()).name(), name(known.level())))
                .collect(Collectors.joining(", "))));
        lines.add("On the path, %d hours in all:".formatted(gap.totalHours()));
        if (gap.missing().isEmpty()) {
            lines.add("- nothing: every skill the goal needs is covered");
        }
        gap.missing().forEach(item -> lines.add("- " + line(item)));
        lines.add("Covered: " + listOr(gap.covered().stream()
                .map(item -> "%s (%s)".formatted(item.skill().name(), name(item.currentLevel()))).toList()));
        lines.add("Skipped thanks to a head start: " + listOr(gap.skipped().stream()
                .map(headStart -> "%s, via %s".formatted(headStart.skill().name(), headStart.from().name())).toList()));
        lines.add("Removed from the goal by the person: " + listOr(profile.adjustments().removed().stream()
                .map(id -> graph.get(id).name()).toList()));
        return String.join("\n", lines);
    }

    private String onPath(GapItem item) {
        var text = new StringBuilder("%s is on your path: %s to %s, about %d hours. %s"
                .formatted(item.skill().name(), name(item.currentLevel()), name(item.targetLevel()),
                        item.estimatedHours(), because(item)));
        if (!item.prerequisites().isEmpty()) {
            text.append(" You learn it after ").append(names(item.prerequisites())).append('.');
        }
        if (item.headStart() != null) {
            text.append(" %s gives you a head start of %d hours."
                    .formatted(item.headStart().from().name(), item.headStart().hoursSaved()));
        }
        return text.toString();
    }

    private String line(GapItem item) {
        var text = "%s: %s to %s, %d h, %s".formatted(item.skill().name(), name(item.currentLevel()),
                name(item.targetLevel()), item.estimatedHours(), because(item).toLowerCase(Locale.ROOT));
        HeadStart headStart = item.headStart();
        return headStart == null ? text : text + " (head start from %s)".formatted(headStart.from().name());
    }

    private String because(GapItem item) {
        return switch (item.reason()) {
            case GOAL -> "Your goal asks for it.";
            case ADDED -> "You added it to your goal.";
            case PREREQUISITE -> {
                var dependents = neededBy(item.skill().id());
                yield "%s need%s it first.".formatted(names(dependents), dependents.size() == 1 ? "s" : "");
            }
        };
    }

    /** The skills on the path that list {@code skillId} as a prerequisite. */
    private List<SkillRef> neededBy(int skillId) {
        return gap.missing().stream()
                .filter(item -> graph.get(item.skill().id()).prerequisiteIds().contains(skillId))
                .map(GapItem::skill)
                .toList();
    }

    private String buildsOn(int skillId) {
        var prerequisites = graph.get(skillId).prerequisiteIds();
        return prerequisites.isEmpty() ? "" : " It builds on %s.".formatted(
                names(prerequisites.stream().map(id -> graph.get(id).ref()).toList()));
    }

    private static String names(List<SkillRef> skills) {
        var names = skills.stream().map(SkillRef::name).toList();
        return switch (names.size()) {
            case 0 -> "other skills on the path";
            case 1 -> names.getFirst();
            default -> String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.getLast();
        };
    }

    private static String listOr(List<String> items) {
        return items.isEmpty() ? "none" : String.join(", ", items);
    }

    private static String name(Level level) {
        return level.name().toLowerCase(Locale.ROOT);
    }
}
