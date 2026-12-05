package com.nedkuj.pathwise.agent.bite;

import com.nedkuj.pathwise.agent.eval.EvalCase;
import com.nedkuj.pathwise.daily.BiteActivity;
import com.nedkuj.pathwise.daily.TodaysBite;
import com.nedkuj.pathwise.gap.GapReason;
import com.nedkuj.pathwise.path.PathStep;
import com.nedkuj.pathwise.path.StepStatus;
import com.nedkuj.pathwise.resource.LessonKind;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillRef;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Eval cases for writing today's bite. */
public final class BiteEvalCases {

    private static final TodaysBite RECORDS = new TodaysBite(
            UUID.fromString("00000000-0000-0000-0000-000000000001"), LocalDate.parse("2026-12-07"), 20,
            new PathStep(new SkillRef(56, "Java"), Level.NONE, Level.BEGINNER, GapReason.GOAL, 20, List.of(),
                    StepStatus.TODO, null, null),
            3, 12,
            new BiteActivity("Records", URI.create("https://dev.java/learn/records/"), "dev.java",
                    "Write a Point record and print two equal points.", LessonKind.LESSON, 4, 13, 1, 1),
            0, false, 0, "Java: Records.", 40, LocalDate.parse("2027-02-01"), false);

    private BiteEvalCases() {
    }

    public static List<EvalCase<?>> cases() {
        return List.of(EvalCase.of("a 20-minute session on records",
                new BitePlanTask(RECORDS, List.of("Kotlin (advanced)")),
                "two to five steps, an outcome to check, and it names records",
                plan -> plan.steps().size() >= 2 && plan.steps().size() <= 5
                        && !plan.doneWhen().isBlank()
                        && (plan.goal() + plan.steps()).toLowerCase(java.util.Locale.ROOT).contains("record"),
                """
                {"goal": "Write your first record and see what Java generates for you.",
                 "steps": [{"minutes": 8, "action": "Read the Records chapter up to compact constructors."},
                           {"minutes": 10, "action": "Write a Point record with x and y, and print two equal points."},
                           {"minutes": 2, "action": "Compare it with a Kotlin data class in one line of notes."}],
                 "doneWhen": "Running main prints two Points and true for equals."}
                """));
    }
}
