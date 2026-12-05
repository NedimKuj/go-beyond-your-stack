package com.nedkuj.pathwise.path;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Where a person stands on their path.
 *
 * @param nextStep the step to work on now, or {@code null} once the path is finished
 * @param percentComplete share of the path's hours already done
 * @param summary one or two sentences saying what is done, what comes next and how long is left
 */
public record ProgressReport(
        UUID profileId,
        int completedSteps,
        int totalSteps,
        int percentComplete,
        PathStep nextStep,
        int remainingHours,
        int weeksRemaining,
        LocalDate estimatedFinish,
        boolean finished,
        String summary,
        PathChange lastChange) {
}
