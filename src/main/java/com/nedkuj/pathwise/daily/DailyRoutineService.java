package com.nedkuj.pathwise.daily;

import com.nedkuj.pathwise.path.LearningPath;
import com.nedkuj.pathwise.path.LearningPathService;
import com.nedkuj.pathwise.path.PathStep;
import com.nedkuj.pathwise.profile.ProfileService;
import com.nedkuj.pathwise.resource.LearningResource;
import com.nedkuj.pathwise.resource.ResourceCatalog;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * The "minutes a day before standup" mode. The path is cut into short sessions on workdays. Each
 * logged session moves the current step along, and the step is marked done once its minutes are in.
 * Missed days are never made up: the next bite is the same size and the finish date moves out.
 */
@Service
public class DailyRoutineService {

    private static final int WORKDAYS_PER_WEEK = 5;
    private static final int LONG_BREAK_WORKDAYS = 3;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);

    private final DailyRoutineRepository routines;
    private final ProfileService profiles;
    private final LearningPathService paths;
    private final ResourceCatalog resources;
    private final Clock clock;

    public DailyRoutineService(
            DailyRoutineRepository routines,
            ProfileService profiles,
            LearningPathService paths,
            ResourceCatalog resources,
            Clock clock) {
        this.routines = routines;
        this.profiles = profiles;
        this.paths = paths;
        this.resources = resources;
        this.clock = clock;
    }

    /**
     * Starts the routine, or changes its length. The profile's weekly hours follow, so the path's
     * weeks and finish date match the routine.
     */
    public TodaysBite start(UUID profileId, int minutesPerDay) {
        profiles.get(profileId);
        var routine = routines.findByProfileId(profileId)
                .map(existing -> existing.withMinutesPerDay(minutesPerDay))
                .orElseGet(() -> DailyRoutine.start(profileId, minutesPerDay));
        routines.save(routine);
        profiles.changeHoursPerWeek(
                profileId, hoursPerWeek(minutesPerDay), "%d minutes a day before standup".formatted(minutesPerDay));
        return today(profileId);
    }

    public void stop(UUID profileId) {
        routines.findByProfileId(profileId).ifPresent(routines::delete);
    }

    public Optional<DailyRoutine> find(UUID profileId) {
        return routines.findByProfileId(profileId);
    }

    public TodaysBite today(UUID profileId) {
        return bite(routine(profileId), paths.path(profileId), null);
    }

    /** Logs today's session. When the step's minutes are all in, the step is marked done. */
    public TodaysBite logSession(UUID profileId) {
        var routine = routine(profileId);
        var next = paths.path(profileId).steps().stream().filter(step -> !step.isDone()).findFirst();
        if (next.isEmpty()) {
            return today(profileId);
        }
        var step = next.get();
        var today = LocalDate.now(clock);
        int spent = routine.minutesInto(step.skill().id()) + routine.minutesPerDay();
        if (spent < minutesFor(step)) {
            routines.save(routine.withSession(step.skill().id(), spent, today));
            return today(profileId);
        }
        routines.save(routine.withSession(0, 0, today));
        paths.completeStep(profileId, step.skill().id());
        return bite(routine(profileId), paths.path(profileId), step);
    }

    static int hoursPerWeek(int minutesPerDay) {
        return Math.max(1, Math.round(minutesPerDay * WORKDAYS_PER_WEEK / 60f));
    }

    private DailyRoutine routine(UUID profileId) {
        return routines.findByProfileId(profileId).orElseThrow(() -> new RoutineNotStartedException(profileId));
    }

    private TodaysBite bite(DailyRoutine routine, LearningPath path, PathStep justFinished) {
        var today = LocalDate.now(clock);
        int minutes = routine.minutesPerDay();
        boolean doneToday = today.equals(routine.lastSessionOn());
        int missed = routine.lastSessionOn() == null || doneToday ? 0 : Workdays.between(routine.lastSessionOn(), today);

        var next = path.steps().stream().filter(step -> !step.isDone()).findFirst();
        if (next.isEmpty()) {
            var message = path.steps().isEmpty()
                    ? "Nothing to learn for this goal: you already have every skill it needs."
                    : "Every step is done. That was %d short mornings well spent.".formatted(routine.sessionsDone());
            return new TodaysBite(path.profileId(), today, minutes, null, 0, 0, null, null, doneToday, missed,
                    message, 0, today, true);
        }

        var step = next.get();
        int into = routine.minutesInto(step.skill().id());
        int sessionsInStep = Math.max(1, Math.ceilDiv(minutesFor(step), minutes));
        int session = Math.min(sessionsInStep, into / minutes + 1);
        int sessionsLeft = Math.ceilDiv(Math.max(0, path.remainingHours() * 60 - into), minutes);
        var firstDay = Workdays.onOrAfter(doneToday ? today.plusDays(1) : today);
        var finishOn = sessionsLeft == 0 ? today : Workdays.nth(firstDay, sessionsLeft);

        var options = resources.forSkill(step.skill().id());
        var resource = options.isEmpty() ? null : options.get((session - 1) % options.size());
        var focus = focus(step, session, sessionsInStep, resource);
        var message = message(routine, step, session, sessionsInStep, doneToday, missed, finishOn, justFinished);
        return new TodaysBite(path.profileId(), today, minutes, step, session, sessionsInStep, focus, resource,
                doneToday, missed, message, sessionsLeft, finishOn, false);
    }

    private static int minutesFor(PathStep step) {
        return step.estimatedHours() * 60;
    }

    private static String focus(PathStep step, int session, int sessionsInStep, LearningResource resource) {
        var skill = step.skill().name();
        if (session == sessionsInStep && sessionsInStep > 1) {
            return "Wrap up %s: build something small with it from start to finish.".formatted(skill);
        }
        var headStart = step.headStart();
        if (headStart != null && session <= headStart.focus().size()) {
            return "%s. Skim the rest, you know it from %s."
                    .formatted(headStart.focus().get(session - 1), headStart.from().name());
        }
        if (resource == null) {
            return "Practise %s: one small exercise, and note one question for tomorrow.".formatted(skill);
        }
        return session == 1
                ? "Start with %s: read the overview and try the first example.".formatted(resource.title())
                : "Carry on with %s where you stopped.".formatted(resource.title());
    }

    private static String message(
            DailyRoutine routine,
            PathStep step,
            int session,
            int sessionsInStep,
            boolean doneToday,
            int missed,
            LocalDate finishOn,
            PathStep justFinished) {
        var skill = step.skill().name();
        if (justFinished != null) {
            return "%s is done. Next up: %s.".formatted(justFinished.skill().name(), skill);
        }
        if (doneToday) {
            return "Today's bite is done. Next time: session %d of %d on %s.".formatted(session, sessionsInStep, skill);
        }
        if (routine.lastSessionOn() == null) {
            return "Day one: %d minutes on %s, then off to standup.".formatted(routine.minutesPerDay(), skill);
        }
        if (missed >= LONG_BREAK_WORKDAYS) {
            return "Welcome back. Spend the first few minutes looking over where you stopped. No catch-up needed: "
                    + "the plan now ends on %s.".formatted(DAY.format(finishOn));
        }
        if (missed > 0) {
            return "Welcome back. No catch-up needed: today's bite is the usual size, and the plan moves to %s."
                    .formatted(DAY.format(finishOn));
        }
        return "Session %d of %d on %s.".formatted(session, sessionsInStep, skill);
    }
}
