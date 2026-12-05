package com.nedkuj.pathwise.gap;

import com.nedkuj.pathwise.goal.GoalResolver;
import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.profile.Profile;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.Skill;
import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Works out which skills a profile is missing for its goal: the goal's requirements plus the ones
 * added by hand, minus the ones removed by hand, plus every prerequisite they pull in, minus what
 * the person already knows well enough. Skills the person knows a close relative of get a head
 * start: fewer hours, or no step at all.
 */
@Component
public class GapAnalyzer {

    private final SkillGraph graph;
    private final GoalResolver goals;
    private final EffortEstimator effort;
    private final HeadStartRules headStartRules;

    public GapAnalyzer(SkillGraph graph, GoalResolver goals, EffortEstimator effort, HeadStartRules headStartRules) {
        this.graph = graph;
        this.goals = goals;
        this.effort = effort;
        this.headStartRules = headStartRules;
    }

    public GapAnalysis analyze(Profile profile) {
        var targets = targetsFor(profile);

        var covered = new ArrayList<CoveredSkill>();
        var headStarts = new ArrayList<HeadStart>();
        Map<Integer, HeadStart> headStartBySkill = new HashMap<>();
        var toLearn = new ArrayList<Target>();
        for (var target : targets.values()) {
            var skill = graph.get(target.skillId());
            var current = profile.levelOf(skill.id());
            if (current.isAtLeast(target.level())) {
                covered.add(new CoveredSkill(skill.ref(), current, target.level()));
                continue;
            }
            var headStart = headStartFor(profile, skill, target.level());
            headStart.ifPresent(found -> {
                headStarts.add(found);
                headStartBySkill.put(skill.id(), found);
            });
            if (headStart.filter(HeadStart::skipped).isEmpty()) {
                toLearn.add(target);
            }
        }

        var stillMissing = toLearn.stream().map(Target::skillId).toList();
        var missing = new ArrayList<GapItem>();
        for (var target : toLearn) {
            var skill = graph.get(target.skillId());
            var current = profile.levelOf(skill.id());
            var prerequisites = skill.prerequisiteIds().stream()
                    .filter(stillMissing::contains)
                    .map(id -> graph.get(id).ref())
                    .toList();
            var headStart = headStartBySkill.get(skill.id());
            int hours = headStart == null
                    ? effort.hours(skill, current, target.level(), profile.yearsOfExperience())
                    : headStart.hoursLeft();
            missing.add(new GapItem(
                    skill.ref(), current, target.level(), target.reason(), hours, prerequisites, headStart));
        }
        int totalHours = missing.stream().mapToInt(GapItem::estimatedHours).sum();
        int hoursSaved = headStarts.stream().mapToInt(HeadStart::hoursSaved).sum();
        return new GapAnalysis(profile.id(), missing, covered, totalHours, headStarts, hoursSaved);
    }

    /** The head start that saves the most hours on {@code skill}, if the person knows a related skill well enough. */
    private Optional<HeadStart> headStartFor(Profile profile, Skill skill, Level target) {
        var current = profile.levelOf(skill.id());
        int years = profile.yearsOfExperience();
        int plainHours = effort.hours(skill, current, target, years);
        return headStartRules.into(skill.id()).stream()
                .filter(rule -> profile.levelOf(rule.from()).isAtLeast(rule.minLevel()))
                .map(rule -> {
                    var startsAt = Level.max(current, rule.startsAt());
                    int hoursLeft = startsAt.isAtLeast(target)
                            ? 0
                            : Math.max(1, effort.hours(skill, startsAt, target, years) * (100 - rule.savesPercent()) / 100);
                    return new HeadStart(
                            skill.ref(),
                            graph.get(rule.from()).ref(),
                            profile.levelOf(rule.from()),
                            plainHours - hoursLeft,
                            hoursLeft,
                            hoursLeft == 0,
                            rule.why(),
                            rule.skip(),
                            rule.focus());
                })
                .filter(headStart -> headStart.hoursSaved() > 0)
                .max(Comparator.comparingInt(HeadStart::hoursSaved));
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
        for (Requirement cap : adjustments.lowered()) {
            targets.computeIfPresent(cap.skillId(), (id, target) -> target.level().isAtLeast(cap.level())
                    ? new Target(id, cap.level(), target.reason())
                    : target);
        }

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
