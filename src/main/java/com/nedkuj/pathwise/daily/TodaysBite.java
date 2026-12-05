package com.nedkuj.pathwise.daily;

import com.nedkuj.pathwise.path.PathStep;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Today's short session on the path.
 *
 * @param step the step the session belongs to, or {@code null} once the path is finished
 * @param session which session of the step this is, counted from 1
 * @param sessionsInStep how many sessions of {@code minutesPerDay} the step takes in all
 * @param activity the page to open and the task to do; {@code null} once the path is finished
 * @param basicsSkipped lessons of the step's plan left out because a skill you know covers them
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
        BiteActivity activity,
        int basicsSkipped,
        boolean doneToday,
        int missedWorkdays,
        String message,
        int sessionsLeft,
        LocalDate finishOn,
        boolean finished) {
}
