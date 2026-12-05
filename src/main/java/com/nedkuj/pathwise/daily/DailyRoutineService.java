package com.nedkuj.pathwise.daily;

import com.nedkuj.pathwise.path.LearningPath;
import com.nedkuj.pathwise.path.LearningPathService;
import com.nedkuj.pathwise.path.PathStep;
import com.nedkuj.pathwise.profile.ProfileService;
import com.nedkuj.pathwise.resource.LessonKind;
import com.nedkuj.pathwise.resource.LessonPlans;
import com.nedkuj.pathwise.resource.ResourceCatalog;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The "minutes a day before standup" mode. The path is cut into short sessions on workdays, and each
 * session is one specific chapter (or a part of it) with a task, taken in order from the skill's
 * lesson plan, then a project to build. Each logged session moves the step along, and the step is
 * marked done after its last session. Missed days are never made up: the next bite is the same size
 * and the finish date moves out.
 */
@Service
@Transactional
public class DailyRoutineService {

    private static final int WORKDAYS_PER_WEEK = 5;
    private static final int LONG_BREAK_WORKDAYS = 3;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);

    private final DailyRoutineRepository routines;
    private final ProfileService profiles;
    private final LearningPathService paths;
    private final ResourceCatalog resources;
    private final LessonPlans lessons;
    private final Clock clock;

    public DailyRoutineService(
            DailyRoutineRepository routines,
            ProfileService profiles,
            LearningPathService paths,
            ResourceCatalog resources,
            LessonPlans lessons,
            Clock clock) {
        this.routines = routines;
        this.profiles = profiles;
        this.paths = paths;
        this.resources = resources;
        this.lessons = lessons;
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

    /** Logs today's session. After the step's last session, the step is marked done. */
    public TodaysBite logSession(UUID profileId) {
        var routine = routine(profileId);
        return paths.path(profileId).nextStep()
                .map(step -> logSession(profileId, routine, step))
                .orElseGet(() -> today(profileId));
    }

    private TodaysBite logSession(UUID profileId, DailyRoutine routine, PathStep step) {
        var today = LocalDate.now(clock);
        int minutes = routine.minutesPerDay();
        int into = routine.minutesInto(step.skill().id());
        if (session(into, minutes) < sessionsFor(step, minutes)) {
            routines.save(routine.withSession(step.skill().id(), into + minutes, today));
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

        var next = path.nextStep();
        if (next.isEmpty()) {
            var message = path.steps().isEmpty()
                    ? "Nothing to learn for this goal: you already have every skill it needs."
                    : "Every step is done. That was %d short mornings well spent.".formatted(routine.sessionsDone());
            return new TodaysBite(path.profileId(), today, minutes, null, 0, 0, null, 0, doneToday, missed,
                    message, 0, today, true);
        }

        var step = next.orElseThrow();
        int into = routine.minutesInto(step.skill().id());
        int sessionsInStep = sessionsFor(step, minutes);
        int session = Math.min(sessionsInStep, session(into, minutes));
        int sessionsLeft = sessionsInStep - session + 1 + path.steps().stream()
                .filter(later -> !later.isDone() && later != step)
                .mapToInt(later -> sessionsFor(later, minutes))
                .sum();
        var firstDay = Workdays.onOrAfter(doneToday ? today.plusDays(1) : today);
        var finishOn = Workdays.nth(firstDay, sessionsLeft);

        var activity = activity(step, session, sessionsInStep, minutes);
        int skipped = step.headStart() == null
                ? 0
                : (int) lessons.forSkill(step.skill().id()).stream().filter(lesson -> lesson.basics()).count();
        var message = message(routine, step, activity, doneToday, missed, finishOn, justFinished);
        return new TodaysBite(path.profileId(), today, minutes, step, session, sessionsInStep, activity, skipped,
                doneToday, missed, message, sessionsLeft, finishOn, false);
    }

    private static int session(int minutesInto, int minutesPerDay) {
        return minutesInto / minutesPerDay + 1;
    }

    /** Sessions the step takes: its estimate, or more when its lesson plan needs more. */
    private int sessionsFor(PathStep step, int minutesPerDay) {
        int estimated = Math.max(1, Math.ceilDiv(minutesFor(step), minutesPerDay));
        var plan = lessons.forSkill(step.skill().id());
        return plan.isEmpty() ? estimated : syllabus(step, minutesPerDay).sessions(estimated);
    }

    private Syllabus syllabus(PathStep step, int minutesPerDay) {
        return Syllabus.of(lessons.forSkill(step.skill().id()), step.headStart() != null, minutesPerDay);
    }

    /**
     * The session's page and task: the next lesson of the skill's plan, or for a skill without a plan,
     * its first resource worked through in order, ending with a small build.
     */
    private BiteActivity activity(PathStep step, int session, int sessionsInStep, int minutesPerDay) {
        if (!lessons.forSkill(step.skill().id()).isEmpty()) {
            return syllabus(step, minutesPerDay).at(session, sessionsInStep);
        }
        var skill = step.skill().name();
        var options = resources.forSkill(step.skill().id());
        if (session == sessionsInStep && sessionsInStep > 1) {
            var url = options.isEmpty() ? null : options.getFirst().url();
            var source = options.isEmpty() ? null : options.getFirst().host();
            return new BiteActivity("Wrap up " + skill, url, source,
                    "Build something small with %s from start to finish.".formatted(skill),
                    LessonKind.PROJECT, 2, 2, 1, 1);
        }
        int parts = Math.max(1, sessionsInStep - 1);
        if (options.isEmpty()) {
            return new BiteActivity("Practise " + skill, null, null,
                    "Do one small %s exercise and note one question for tomorrow.".formatted(skill),
                    LessonKind.LESSON, 1, 2, session, parts);
        }
        var resource = options.getFirst();
        var task = session == 1
                ? "Read the first chapter and try its first example."
                : "Carry on from where you stopped last time, and note where you stop today.";
        return new BiteActivity(resource.title(), resource.url(), resource.host(), task,
                LessonKind.LESSON, 1, 2, session, parts);
    }

    private static int minutesFor(PathStep step) {
        return step.estimatedHours() * 60;
    }

    private static String message(
            DailyRoutine routine,
            PathStep step,
            BiteActivity activity,
            boolean doneToday,
            int missed,
            LocalDate finishOn,
            PathStep justFinished) {
        var skill = step.skill().name();
        if (justFinished != null) {
            return "%s is done. Next up: %s.".formatted(justFinished.skill().name(), skill);
        }
        if (doneToday) {
            return "Today's bite is done. Next time: %s.".formatted(label(activity));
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
        return "%s: %s.".formatted(skill, label(activity));
    }

    /** For example "Closures (part 2 of 3)". */
    private static String label(BiteActivity activity) {
        return activity.parts() > 1
                ? "%s (part %d of %d)".formatted(activity.title(), activity.part(), activity.parts())
                : activity.title();
    }
}
