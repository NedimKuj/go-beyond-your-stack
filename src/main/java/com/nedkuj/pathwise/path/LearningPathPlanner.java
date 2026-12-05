package com.nedkuj.pathwise.path;

import com.nedkuj.pathwise.gap.GapAnalysis;
import com.nedkuj.pathwise.gap.GapItem;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import org.springframework.stereotype.Component;

/**
 * Orders the missing skills so every prerequisite comes before the skills that need it. Among the
 * skills that are ready to learn, the one the gap analysis listed first goes first, so the goal's
 * own order is kept wherever prerequisites allow.
 */
@Component
public class LearningPathPlanner {

    public List<PathStep> plan(GapAnalysis gap) {
        var items = gap.missing();
        Map<Integer, Integer> position = new HashMap<>();
        for (int i = 0; i < items.size(); i++) {
            position.put(items.get(i).skill().id(), i);
        }

        Map<Integer, Integer> waitingOn = new HashMap<>();
        Map<Integer, List<GapItem>> unlocks = new HashMap<>();
        for (var item : items) {
            waitingOn.put(item.skill().id(), item.prerequisites().size());
            for (var prerequisite : item.prerequisites()) {
                unlocks.computeIfAbsent(prerequisite.id(), id -> new ArrayList<>()).add(item);
            }
        }

        var ready = new PriorityQueue<GapItem>(Comparator.comparingInt(item -> position.get(item.skill().id())));
        items.stream().filter(item -> item.prerequisites().isEmpty()).forEach(ready::add);

        var steps = new ArrayList<PathStep>();
        while (!ready.isEmpty()) {
            var item = ready.poll();
            steps.add(PathStep.from(item));
            for (var dependent : unlocks.getOrDefault(item.skill().id(), List.of())) {
                if (waitingOn.merge(dependent.skill().id(), -1, Integer::sum) == 0) {
                    ready.add(dependent);
                }
            }
        }
        if (steps.size() != items.size()) {
            throw new IllegalStateException("Prerequisite cycle in gap for profile " + gap.profileId());
        }
        return steps;
    }
}
