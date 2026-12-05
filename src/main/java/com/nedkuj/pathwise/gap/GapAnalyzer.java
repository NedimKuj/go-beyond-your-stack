package com.nedkuj.pathwise.gap;

import com.nedkuj.pathwise.goal.GoalResolver;
import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.profile.Profile;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.Skill;
import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Works out which skills a profile is missing for its goal: the goal's requirements plus the ones
 * added by hand, minus the ones removed by hand, plus every prerequisite they pull in, minus what
 * the person already knows well enough.
 */
@Component
public class GapAnalyzer {

    private final SkillGraph graph;
    private final GoalResolver goals;
    private final EffortEstimator effort;

    public GapAnalyzer(SkillGraph graph, GoalResolver goals, EffortEstimator effort) {
        this.graph = graph;
        this.goals = goals;
        this.effort = effort;
    }

    public GapAnalysis analyze(Profile profile) {
        var targets = targetsFor(profile);

        var missing = new ArrayList<GapItem>();
        var covered = new ArrayList<CoveredSkill>();
        for (var target : targets.values()) {
            var skill = graph.get(target.skillId());
            var current = profile.levelOf(skill.id());
            if (current.isAtLeast(target.level())) {
                covered.add(new CoveredSkill(skill.ref(), current, target.level()));
            } else {
                var prerequisites = skill.prerequisiteIds().stream()
                        .filter(targets::containsKey)
                        .filter(id -> !profile.levelOf(id).isAtLeast(targets.get(id).level()))
                        .map(id -> graph.get(id).ref())
                        .toList();
                int hours = effort.hours(skill, current, target.level(), profile.yearsOfExperience());
                missing.add(new GapItem(skill.ref(), current, target.level(), target.reason(), hours, prerequisites));
            }
        }
        int totalHours = missing.stream().mapToInt(GapItem::estimatedHours).sum();
        return new GapAnalysis(profile.id(), missing, covered, totalHours);
    }

    private Map<Integer, Target> targetsFor(Profile profile) {
        var adjustments = profile.adjustments();
        var targets = new LinkedHashMap<Integer, Target>();
        for (Requirement requirement : goals.requirementsFor(profile.goal())) {
            merge(targets, requirement.skillId(), requirement.level(), GapReason.GOAL);
        }
        for (Requirement requirement : adjustments.added()) {
            merge(targets, requirement.skillId(), requirement.level(), GapReason.ADDED);
        }
        adjustments.removed().forEach(targets::remove);

        var queue = new ArrayDeque<>(targets.values());
        while (!queue.isEmpty()) {
            var target = queue.poll();
            Skill skill = graph.get(target.skillId());
            var needed = target.level().prerequisiteLevel();
            for (int prerequisite : skill.prerequisiteIds()) {
                if (adjustments.isRemoved(prerequisite)) {
                    continue;
                }
                if (merge(targets, prerequisite, needed, GapReason.PREREQUISITE)) {
                    queue.add(targets.get(prerequisite));
                }
            }
        }
        return targets;
    }

    /** Adds or raises a target; returns whether anything changed. Keeps the first, stronger reason. */
    private static boolean merge(Map<Integer, Target> targets, int skillId, Level level, GapReason reason) {
        var existing = targets.get(skillId);
        if (existing == null) {
            targets.put(skillId, new Target(skillId, level, reason));
            return true;
        }
        if (existing.level().isAtLeast(level)) {
            return false;
        }
        targets.put(skillId, new Target(skillId, level, existing.reason()));
        return true;
    }

    private record Target(int skillId, Level level, GapReason reason) {
    }
}
