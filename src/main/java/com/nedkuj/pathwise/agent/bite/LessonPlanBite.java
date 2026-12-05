package com.nedkuj.pathwise.agent.bite;

import com.nedkuj.pathwise.daily.BiteActivity;
import com.nedkuj.pathwise.daily.TodaysBite;
import com.nedkuj.pathwise.resource.LessonKind;
import java.util.List;

/**
 * The plan for today's session when Claude can't write one: the lesson plan's own task, split into
 * reading, doing and a short note, with the task itself as the outcome to check.
 */
final class LessonPlanBite {

    private static final int NOTE_MINUTES = 2;

    private LessonPlanBite() {
    }

    static BitePlanDraft of(TodaysBite bite) {
        var activity = bite.activity();
        int minutes = bite.minutesPerDay();
        int note = minutes > 2 * NOTE_MINUTES ? NOTE_MINUTES : 0;
        int first = activity.kind() == LessonKind.PROJECT ? Math.max(1, (minutes - note) / 4) : Math.max(1, (minutes - note) * 2 / 5);
        int second = Math.max(1, minutes - note - first);

        var steps = activity.kind() == LessonKind.PROJECT
                ? List.of(
                        new BitePlanStep(first, "Reread where you stopped and pick the next small piece of %s to build."
                                .formatted(activity.title())),
                        new BitePlanStep(second, activity.task()))
                : List.of(
                        new BitePlanStep(first, "Read %s%s.".formatted(activity.title(), partOf(activity))),
                        new BitePlanStep(second, activity.task()));
        if (note > 0) {
            steps = List.of(steps.get(0), steps.get(1),
                    new BitePlanStep(note, "Write one line on what you will pick up next time."));
        }
        return new BitePlanDraft(
                "Finish today's %s on %s: %s".formatted(
                        activity.kind() == LessonKind.PROJECT ? "build step" : "chapter",
                        bite.step().skill().name(), activity.title()),
                steps,
                "You have done the task above and can explain in one sentence what %s covers."
                        .formatted(activity.title()));
    }

    private static String partOf(BiteActivity activity) {
        return activity.parts() > 1 ? " (part %d of %d)".formatted(activity.part(), activity.parts()) : "";
    }
}
