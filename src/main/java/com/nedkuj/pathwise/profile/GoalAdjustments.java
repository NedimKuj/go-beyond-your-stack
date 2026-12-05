package com.nedkuj.pathwise.profile;

import com.nedkuj.pathwise.goal.Requirement;
import java.util.ArrayList;
import java.util.List;

/**
 * Skills the person added to or removed from what their goal asks for. A removed skill is left out
 * of the gap entirely, even where another skill lists it as a prerequisite.
 */
public record GoalAdjustments(List<Requirement> added, List<Integer> removed) {

    public GoalAdjustments {
        added = List.copyOf(added);
        removed = List.copyOf(removed);
    }

    public static GoalAdjustments none() {
        return new GoalAdjustments(List.of(), List.of());
    }

    public GoalAdjustments withAdded(Requirement requirement) {
        var newAdded = new ArrayList<>(added);
        newAdded.removeIf(existing -> existing.skillId() == requirement.skillId());
        newAdded.add(requirement);
        var newRemoved = new ArrayList<>(removed);
        newRemoved.remove(Integer.valueOf(requirement.skillId()));
        return new GoalAdjustments(newAdded, newRemoved);
    }

    public GoalAdjustments withRemoved(int skillId) {
        var newAdded = new ArrayList<>(added);
        newAdded.removeIf(existing -> existing.skillId() == skillId);
        var newRemoved = new ArrayList<>(removed);
        if (!newRemoved.contains(skillId)) {
            newRemoved.add(skillId);
        }
        return new GoalAdjustments(newAdded, newRemoved);
    }

    /** Takes a removal back, so the goal asks for the skill again as it did before. */
    public GoalAdjustments withRestored(int skillId) {
        var newRemoved = new ArrayList<>(removed);
        newRemoved.remove(Integer.valueOf(skillId));
        return new GoalAdjustments(added, newRemoved);
    }

    public boolean isRemoved(int skillId) {
        return removed.contains(skillId);
    }
}
