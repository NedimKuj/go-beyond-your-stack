package com.nedkuj.pathwise.path;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** A profile's learning path as the API shows it: steps in order, with time totals. */
public record LearningPath(
        UUID profileId,
        List<PathStep> steps,
        int totalHours,
        int remainingHours,
        int hoursPerWeek,
        int weeksRemaining,
        LocalDate estimatedFinish,
        PathChange lastChange) {

    public LearningPath {
        steps = List.copyOf(steps);
    }

    /** The first step still to do, or empty once every step is done. */
    public Optional<PathStep> nextStep() {
        return steps.stream().filter(step -> !step.isDone()).findFirst();
    }
}
