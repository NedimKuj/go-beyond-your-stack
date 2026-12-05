package com.nedkuj.pathwise.daily;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.annotation.Id;

/**
 * A profile's daily learning habit: a few minutes each workday, before standup.
 *
 * @param id assigned on first save
 * @param stepSkillId the step the minutes below belong to; when the path's next step changes, they
 *     start again from zero
 * @param minutesIntoStep minutes already spent on that step
 * @param lastSessionOn the day of the last logged session, or {@code null} before the first one
 */
public record DailyRoutine(
        @Id UUID id,
        UUID profileId,
        int minutesPerDay,
        int stepSkillId,
        int minutesIntoStep,
        LocalDate lastSessionOn,
        int sessionsDone) {

    static DailyRoutine start(UUID profileId, int minutesPerDay) {
        return new DailyRoutine(null, profileId, minutesPerDay, 0, 0, null, 0);
    }

    DailyRoutine withId(UUID newId) {
        return new DailyRoutine(newId, profileId, minutesPerDay, stepSkillId, minutesIntoStep, lastSessionOn, sessionsDone);
    }

    DailyRoutine withMinutesPerDay(int minutes) {
        return new DailyRoutine(id, profileId, minutes, stepSkillId, minutesIntoStep, lastSessionOn, sessionsDone);
    }

    /** Minutes already spent on {@code skillId}; zero if the routine was tracking another step. */
    int minutesInto(int skillId) {
        return stepSkillId == skillId ? minutesIntoStep : 0;
    }

    DailyRoutine withSession(int skillId, int minutesOnStep, LocalDate on) {
        return new DailyRoutine(id, profileId, minutesPerDay, skillId, minutesOnStep, on, sessionsDone + 1);
    }
}
