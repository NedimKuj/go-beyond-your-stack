package com.nedkuj.pathwise.path;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.MappedCollection;

/**
 * A profile's stored path: the steps already done, followed by the steps still to do in learning
 * order. Stored as an aggregate: the plan row, its step rows, and the last change as a JSON column.
 *
 * @param id assigned on first save
 * @param lastChange the most recent change that altered the remaining steps or time, or {@code
 *     null} if the path has not changed since it was created
 */
public record LearningPlan(
        @Id UUID id,
        UUID profileId,
        @MappedCollection(idColumn = "plan_id", keyColumn = "position") List<PathStep> steps,
        int hoursPerWeek,
        PathChange lastChange) {

    public LearningPlan {
        steps = List.copyOf(steps);
    }

    public List<PathStep> done() {
        return steps.stream().filter(PathStep::isDone).toList();
    }

    public List<PathStep> todo() {
        return steps.stream().filter(step -> !step.isDone()).toList();
    }

    public Optional<PathStep> nextStep() {
        return steps.stream().filter(step -> !step.isDone()).findFirst();
    }

    public int remainingHours() {
        return todo().stream().mapToInt(PathStep::estimatedHours).sum();
    }

    public int doneHours() {
        return done().stream().mapToInt(PathStep::estimatedHours).sum();
    }

    public int weeksRemaining() {
        return weeksFor(remainingHours(), hoursPerWeek);
    }

    static int weeksFor(int hours, int hoursPerWeek) {
        return Math.ceilDiv(hours, hoursPerWeek);
    }

    static LearningPlan create(UUID profileId, List<PathStep> steps, int hoursPerWeek) {
        return new LearningPlan(null, profileId, steps, hoursPerWeek, null);
    }

    LearningPlan withId(UUID newId) {
        return new LearningPlan(newId, profileId, steps, hoursPerWeek, lastChange);
    }

    LearningPlan replan(List<PathStep> newSteps, int newHoursPerWeek, PathChange change) {
        return new LearningPlan(id, profileId, newSteps, newHoursPerWeek, change);
    }

    LearningPlan replaceStep(PathStep oldStep, PathStep newStep) {
        var updated = steps.stream().map(step -> step == oldStep ? newStep : step).toList();
        return new LearningPlan(id, profileId, updated, hoursPerWeek, lastChange);
    }
}
