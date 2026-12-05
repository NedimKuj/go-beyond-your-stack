package com.nedkuj.pathwise.agent.recovery;

import com.nedkuj.pathwise.gap.GapAnalyzer;
import com.nedkuj.pathwise.gap.GapReason;
import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.path.PathStep;
import com.nedkuj.pathwise.profile.Profile;
import com.nedkuj.pathwise.skill.Level;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What a recovery plan may give up on one profile's path, and what a plan would save. Only goal
 * skills still to do can be dropped or lowered; a skill another remaining step needs can't be
 * dropped, and a level can only go down, staying above where the person is now.
 */
final class RecoveryOptions {

    private final Profile profile;
    private final List<PathStep> todo;
    private final GapAnalyzer analyzer;
    private final Map<Integer, PathStep> goalSteps;

    RecoveryOptions(Profile profile, List<PathStep> todo, GapAnalyzer analyzer) {
        this.profile = profile;
        this.todo = List.copyOf(todo);
        this.analyzer = analyzer;
        this.goalSteps = todo.stream()
                .filter(step -> step.reason() != GapReason.PREREQUISITE)
                .collect(Collectors.toMap(step -> step.skill().id(), Function.identity()));
    }

    List<PathStep> todo() {
        return todo;
    }

    boolean isGoalStep(int skillId) {
        return goalSteps.containsKey(skillId);
    }

    PathStep step(int skillId) {
        return goalSteps.get(skillId);
    }

    /** The level one below the step's target, if that is still above where the person is now. */
    Level lowerLevelFor(int skillId) {
        var step = goalSteps.get(skillId);
        var lower = Level.values()[step.targetLevel().ordinal() - 1];
        return lower.ordinal() > step.fromLevel().ordinal() ? lower : null;
    }

    /** What is wrong with a set of actions; empty when they can be applied. */
    List<String> problemsWith(List<RecoveryAction> actions) {
        var problems = new ArrayList<String>();
        Set<Integer> dropped = actions.stream()
                .filter(action -> action.kind() == RecoveryKind.DROP)
                .map(action -> action.skill().id())
                .collect(Collectors.toSet());
        Set<Integer> seen = new HashSet<>();
        for (var action : actions) {
            int id = action.skill().id();
            if (!goalSteps.containsKey(id)) {
                problems.add("%d is not a goal skill still to learn".formatted(id));
                continue;
            }
            var step = goalSteps.get(id);
            if (!seen.add(id)) {
                problems.add("%s is named twice".formatted(step.skill().name()));
            }
            if (action.kind() == RecoveryKind.DROP) {
                todo.stream()
                        .filter(other -> !dropped.contains(other.skill().id()))
                        .filter(other -> other.prerequisites().stream().anyMatch(prerequisite -> prerequisite.id() == id))
                        .findFirst()
                        .ifPresent(other -> problems.add("%s can't be dropped: %s needs it"
                                .formatted(step.skill().name(), other.skill().name())));
            } else if (action.to() == null
                    || action.to().ordinal() >= step.targetLevel().ordinal()
                    || action.to().ordinal() <= step.fromLevel().ordinal()) {
                problems.add("%s can only be lowered to a level between %s and %s".formatted(
                        step.skill().name(), step.fromLevel(), step.targetLevel()));
            }
        }
        return problems;
    }

    int hoursNow() {
        return analyzer.analyze(profile).totalHours();
    }

    /** Hours left on the path once the actions are applied. */
    int hoursWith(List<RecoveryAction> actions) {
        var adjustments = profile.adjustments();
        for (var action : actions) {
            adjustments = action.kind() == RecoveryKind.DROP
                    ? adjustments.withRemoved(action.skill().id())
                    : adjustments.withLowered(new Requirement(action.skill().id(), action.to()));
        }
        return analyzer.analyze(profile.withAdjustments(adjustments)).totalHours();
    }

    int hoursPerWeek() {
        return profile.hoursPerWeek();
    }
}
