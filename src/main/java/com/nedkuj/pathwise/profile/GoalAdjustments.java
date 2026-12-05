package com.nedkuj.pathwise.profile;

import com.nedkuj.pathwise.goal.Requirement;
import java.util.ArrayList;
import java.util.List;

/**
 * Skills the person added to or removed from what their goal asks for. A removed skill is left out
 * of the gap entirely, even where another skill lists it as a prerequisite.
 *
 * @param lowered goal skills the person settled for a lower level of, for example to catch up after a
 *     missed week; a skill that another goal skill needs can still be raised as its prerequisite
 */
public record GoalAdjustments(List<Requirement> added, List<Integer> removed, List<Requirement> lowered) {

    public GoalAdjustments {
        added = List.copyOf(added);
        removed = List.copyOf(removed);
        // Profiles saved before lowering existed have no such field in their JSON.
        lowered = lowered == null ? List.of() : List.copyOf(lowered);
    }

    public GoalAdjustments(List<Requirement> added, List<Integer> removed) {
        this(added, removed, List.of());
    }

    public static GoalAdjustments none() {
        return new GoalAdjustments(List.of(), List.of(), List.of());
    }

    public GoalAdjustments withAdded(Requirement requirement) {
        var newAdded = new ArrayList<>(added);
        newAdded.removeIf(existing -> existing.skillId() == requirement.skillId());
        newAdded.add(requirement);
        var newRemoved = new ArrayList<>(removed);
        newRemoved.remove(Integer.valueOf(requirement.skillId()));
        return new GoalAdjustments(newAdded, newRemoved, lowered);
    }

    public GoalAdjustments withRemoved(int skillId) {
        var newAdded = new ArrayList<>(added);
        newAdded.removeIf(existing -> existing.skillId() == skillId);
        var newRemoved = new ArrayList<>(removed);
        if (!newRemoved.contains(skillId)) {
            newRemoved.add(skillId);
        }
        return new GoalAdjustments(newAdded, newRemoved, lowered);
    }

    /** Takes a removal back, so the goal asks for the skill again as it did before. */
    public GoalAdjustments withRestored(int skillId) {
        var newRemoved = new ArrayList<>(removed);
        newRemoved.remove(Integer.valueOf(skillId));
        return new GoalAdjustments(added, newRemoved, lowered);
    }

    /** Settles for {@code requirement}'s level of a goal skill, in place of the higher level the goal asks for. */
    public GoalAdjustments withLowered(Requirement requirement) {
        var newLowered = new ArrayList<>(lowered);
        newLowered.removeIf(existing -> existing.skillId() == requirement.skillId());
        newLowered.add(requirement);
        return new GoalAdjustments(added, removed, newLowered);
    }

    /** Takes a lowering back, so the goal asks for its own level again. */
    public GoalAdjustments withoutLowering(int skillId) {
        var newLowered = new ArrayList<>(lowered);
        newLowered.removeIf(existing -> existing.skillId() == skillId);
        return new GoalAdjustments(added, removed, newLowered);
    }

    public boolean isRemoved(int skillId) {
        return removed.contains(skillId);
    }
}
