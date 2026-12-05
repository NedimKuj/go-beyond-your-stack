package com.nedkuj.pathwise.agent.order;

import com.nedkuj.pathwise.agent.SkillMentions;
import com.nedkuj.pathwise.path.LearningPathPlanner;
import com.nedkuj.pathwise.path.PathStep;
import com.nedkuj.pathwise.path.Prerequisite;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Answers a push-back on the order without the LLM. It finds the steps the message names and reads
 * "before", "after", "first" or "later" around them, moves the first named step that way as far as
 * prerequisites allow, and says what held it back. Plain code, so it always answers the same way.
 */
@Component
class PrerequisiteOrderFallback {

    private static final Pattern LATER = Pattern.compile(
            "\\b(after|later|last|postpone|delay|not yet)\\b", Pattern.CASE_INSENSITIVE);

    private final LearningPathPlanner planner;

    PrerequisiteOrderFallback(LearningPathPlanner planner) {
        this.planner = planner;
    }

    OrderDecision answer(List<PathStep> todo, String request) {
        var mentions = SkillMentions.in(request, todo.stream().map(PathStep::skill).toList());
        if (mentions.isEmpty()) {
            return new OrderDecision(todo, "I couldn't tell which steps you mean, so the order stays as it is. "
                    + "Name them, for example \"%s before %s\"."
                    .formatted(todo.getLast().skill().name(), todo.getFirst().skill().name()));
        }

        var moved = mentions.getFirst();
        var anchor = mentions.size() > 1 ? mentions.get(1).skill() : null;
        // With two steps named, the words between them say which way: "Docker before Spring".
        var between = anchor == null
                ? request
                : request.substring(moved.at(), Math.max(moved.at(), mentions.get(1).at()));
        boolean later = LATER.matcher(between).find();

        var wanted = wantedOrder(todo, moved.skill(), anchor, later);
        var proposed = planner.arrange(todo, wanted);
        return new OrderDecision(proposed, reply(todo, proposed, moved.skill(), anchor, later));
    }

    private static List<Integer> wantedOrder(List<PathStep> todo, SkillRef moved, SkillRef anchor, boolean later) {
        var ids = todo.stream().map(step -> step.skill().id()).collect(Collectors.toCollection(ArrayList::new));
        ids.remove(Integer.valueOf(moved.id()));
        if (anchor == null) {
            ids.add(later ? ids.size() : 0, moved.id());
        } else {
            int at = ids.indexOf(anchor.id());
            ids.add(later ? at + 1 : at, moved.id());
        }
        return ids;
    }

    private static String reply(
            List<PathStep> todo, List<PathStep> proposed, SkillRef moved, SkillRef anchor, boolean later) {
        int before = position(todo, moved);
        int after = position(proposed, moved);
        var name = moved.name();
        if (anchor != null && moved.id() != anchor.id()) {
            boolean placed = later
                    ? after > position(proposed, anchor)
                    : after < position(proposed, anchor);
            if (placed) {
                return before == after
                        ? "%s already comes %s %s, so the order stays as it is.".formatted(name, later ? "after" : "before", anchor.name())
                        : "Done: %s now comes %s %s, as step %d.%s".formatted(
                                name, later ? "after" : "before", anchor.name(), after, broughtAlong(todo, proposed, moved));
            }
            return later
                    ? "%s can't move after %s: %s needs it first. The order stays as close to what you asked as the prerequisites allow."
                            .formatted(name, anchor.name(), dependentsOf(proposed, moved, anchor))
                    : "%s can't come before %s, because it needs %s first. %s"
                            .formatted(name, anchor.name(), blockers(todo, moved), movedTo(before, after, name, false));
        }
        if (before == after) {
            return later
                    ? "%s stays at step %d: %s needs it first.".formatted(name, after, dependentsOf(proposed, moved, null))
                    : "%s stays at step %d: it needs %s first.".formatted(name, after, blockers(todo, moved));
        }
        return movedTo(before, after, name, later);
    }

    private static String movedTo(int before, int after, String name, boolean later) {
        if (before == after) {
            return "It stays at step %d.".formatted(after);
        }
        return later
                ? "%s moves from step %d to step %d.".formatted(name, before, after)
                : "%s moves from step %d to step %d, with what it needs just ahead of it.".formatted(name, before, after);
    }

    /** Names the prerequisites that moved up with {@code skill}, as a sentence; empty when none did. */
    private static String broughtAlong(List<PathStep> todo, List<PathStep> proposed, SkillRef skill) {
        var step = proposed.get(position(proposed, skill) - 1);
        var moved = step.prerequisites().stream()
                .filter(prerequisite -> todo.stream().anyMatch(pending -> pending.skill().id() == prerequisite.id()))
                .map(prerequisite -> new SkillRef(prerequisite.id(), prerequisite.name()))
                .filter(prerequisite -> position(proposed, prerequisite) < position(todo, prerequisite))
                .map(SkillRef::name)
                .toList();
        if (moved.isEmpty()) {
            return "";
        }
        return " %s %s up with it, since %s needs %s first.".formatted(
                String.join(" and ", moved), moved.size() == 1 ? "moves" : "move", skill.name(),
                moved.size() == 1 ? "it" : "them");
    }

    /** The steps still to do that {@code skill} needs, as prose. */
    private static String blockers(List<PathStep> todo, SkillRef skill) {
        Set<Integer> pending = todo.stream().map(step -> step.skill().id()).collect(Collectors.toSet());
        var names = todo.stream()
                .filter(step -> step.skill().id() == skill.id())
                .flatMap(step -> step.prerequisites().stream())
                .filter(prerequisite -> pending.contains(prerequisite.id()))
                .map(Prerequisite::name)
                .toList();
        return names.isEmpty() ? "the steps before it" : String.join(" and ", names);
    }

    /** The steps that need {@code skill}, as prose; {@code anchor} first when it is one of them. */
    private static String dependentsOf(List<PathStep> steps, SkillRef skill, SkillRef anchor) {
        var names = steps.stream()
                .filter(step -> step.prerequisites().stream().anyMatch(prerequisite -> prerequisite.id() == skill.id()))
                .map(step -> step.skill().name())
                .toList();
        if (anchor != null && names.contains(anchor.name())) {
            return anchor.name();
        }
        return names.isEmpty() ? "a later step" : String.join(" and ", names);
    }

    private static int position(List<PathStep> steps, SkillRef skill) {
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i).skill().id() == skill.id()) {
                return i + 1;
            }
        }
        throw new IllegalArgumentException(skill.name() + " is not on the path");
    }
}
