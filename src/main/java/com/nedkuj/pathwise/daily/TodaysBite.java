package com.nedkuj.pathwise.daily;

import com.nedkuj.pathwise.path.PathStep;
import com.nedkuj.pathwise.resource.LearningResource;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Today's short session on the path.
 *
 * @param step the step the session belongs to, or {@code null} once the path is finished
 * @param session which session of the step this is, counted from 1
 * @param sessionsInStep how many sessions of {@code minutesPerDay} the step takes in all
 * @param focus what to do in this session, in one sentence; {@code null} once the path is finished
 * @param resource where to do it, or {@code null} when the catalog has nothing for the skill
 * @param doneToday whether a session was already logged today
 * @param missedWorkdays workdays without a session since the last one; never counted against you
 * @param message a friendly line on where you stand, with no catch-up asked for
 * @param sessionsLeft sessions until the whole path is done
 * @param finishOn the workday the path ends at this pace
 */
public record TodaysBite(
        UUID profileId,
        LocalDate date,
        int minutesPerDay,
        PathStep step,
        int session,
        int sessionsInStep,
        String focus,
        LearningResource resource,
        boolean doneToday,
        int missedWorkdays,
        String message,
        int sessionsLeft,
        LocalDate finishOn,
        boolean finished) {
}
