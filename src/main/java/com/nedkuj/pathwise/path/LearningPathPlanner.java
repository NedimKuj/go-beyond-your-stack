package com.nedkuj.pathwise.path;

import com.nedkuj.pathwise.gap.GapAnalysis;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Orders the missing skills so every prerequisite comes before the skills that need it. Among the
 * skills that are ready to learn, the one the person asked to have earlier goes first; after that,
 * the one the gap analysis listed first, so the goal's own order is kept wherever prerequisites allow.
 */
@Component
public class LearningPathPlanner {

    public List<PathStep> plan(GapAnalysis gap) {
        return plan(gap, List.of());
    }

    /**
     * @param preferred skill ids in the order the person asked for; skills not listed follow in the
     *     gap's order
     */
    public List<PathStep> plan(GapAnalysis gap, List<Integer> preferred) {
        var steps = gap.missing().stream().map(PathStep::from).toList();
        var arranged = arrange(steps, preferred);
        if (arranged.size() != steps.size()) {
            throw new IllegalStateException("Prerequisite cycle in gap for profile " + gap.profileId());
        }
        return arranged;
    }

    /**
     * Puts steps in the preferred order as far as their prerequisites allow. A step asked for early
     * brings the steps it needs along with it, just ahead of it; nothing else moves more than that
     * requires. Prerequisites that are not among {@code steps} (already done) hold nothing back.
     *
     * @param preferred skill ids in the order wanted; steps not listed keep their relative order after them
     */
    public List<PathStep> arrange(List<PathStep> steps, List<Integer> preferred) {
        Map<Integer, Integer> rank = new HashMap<>();
        for (int i = 0; i < preferred.size(); i++) {
            rank.putIfAbsent(preferred.get(i), i);
        }
        for (int i = 0; i < steps.size(); i++) {
            rank.putIfAbsent(steps.get(i).skill().id(), preferred.size() + i);
        }

        Map<Integer, PathStep> byId = steps.stream()
                .collect(Collectors.toMap(step -> step.skill().id(), Function.identity()));
        // What a preferred step needs is wanted at least as early as the step itself.
        Map<Integer, Integer> urgency = new HashMap<>(rank);
        steps.stream()
                .filter(step -> rank.get(step.skill().id()) < preferred.size())
                .sorted(Comparator.comparingInt(step -> rank.get(step.skill().id())))
                .forEach(step -> pullForward(step, rank.get(step.skill().id()), byId, urgency));

        Map<Integer, Integer> waitingOn = new HashMap<>();
        Map<Integer, List<PathStep>> unlocks = new HashMap<>();
        for (var step : steps) {
            var pending = step.prerequisites().stream().filter(prerequisite -> byId.containsKey(prerequisite.id())).toList();
            waitingOn.put(step.skill().id(), pending.size());
            for (var prerequisite : pending) {
                unlocks.computeIfAbsent(prerequisite.id(), id -> new ArrayList<>()).add(step);
            }
        }

        var ready = new PriorityQueue<PathStep>(Comparator
                .<PathStep>comparingInt(step -> urgency.get(step.skill().id()))
                .thenComparingInt(step -> rank.get(step.skill().id())));
        steps.stream().filter(step -> waitingOn.get(step.skill().id()) == 0).forEach(ready::add);

        var arranged = new ArrayList<PathStep>(steps.size());
        while (!ready.isEmpty()) {
            var step = ready.poll();
            arranged.add(step);
            for (var dependent : unlocks.getOrDefault(step.skill().id(), List.of())) {
                if (waitingOn.merge(dependent.skill().id(), -1, Integer::sum) == 0) {
                    ready.add(dependent);
                }
            }
        }
        return arranged;
    }

    private static void pullForward(
            PathStep step, int wantedAt, Map<Integer, PathStep> byId, Map<Integer, Integer> urgency) {
        for (var prerequisite : step.prerequisites()) {
            var needed = byId.get(prerequisite.id());
            if (needed != null && urgency.get(prerequisite.id()) > wantedAt) {
                urgency.put(prerequisite.id(), wantedAt);
                pullForward(needed, wantedAt, byId, urgency);
            }
        }
    }

    /**
     * What is wrong with an order for {@code steps}: ids that are unknown, missing or repeated, and
     * steps placed before a prerequisite. Empty when the order can be used as it is.
     */
    public List<String> problemsWith(List<PathStep> steps, List<Integer> order) {
        Map<Integer, PathStep> byId = steps.stream()
                .collect(Collectors.toMap(step -> step.skill().id(), Function.identity()));
        var problems = new ArrayList<String>();
        Set<Integer> seen = new HashSet<>();
        for (int id : order) {
            if (!byId.containsKey(id)) {
                problems.add("%d is not a step still to do".formatted(id));
            } else if (!seen.add(id)) {
                problems.add("%s is listed twice".formatted(byId.get(id).skill().name()));
            }
        }
        steps.stream()
                .filter(step -> !seen.contains(step.skill().id()))
                .forEach(step -> problems.add("%s is left out".formatted(step.skill().name())));

        Set<Integer> placed = new HashSet<>();
        for (int id : order) {
            var step = byId.get(id);
            if (step == null) {
                continue;
            }
            for (var prerequisite : step.prerequisites()) {
                if (byId.containsKey(prerequisite.id()) && !placed.contains(prerequisite.id())) {
                    problems.add("%s comes before %s, which it needs".formatted(step.skill().name(), prerequisite.name()));
                }
            }
            placed.add(id);
        }
        return problems;
    }
}
