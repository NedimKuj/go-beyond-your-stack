package com.nedkuj.pathwise.agent.skips;

import static com.nedkuj.pathwise.support.TestCatalog.JAVA;

import com.nedkuj.pathwise.agent.eval.EvalCase;
import com.nedkuj.pathwise.gap.HeadStart;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;

/** Eval cases for explaining a head start. */
public final class SkipsEvalCases {

    private static final HeadStart KOTLIN_TO_JAVA = new HeadStart(
            new SkillRef(JAVA, "Java"), new SkillRef(124, "Kotlin"), Level.ADVANCED, 32, 48, false,
            "Kotlin runs on the JVM and uses the same libraries.",
            List.of("Collections", "Generics"), List.of("Records", "Checked exceptions"));

    private SkipsEvalCases() {
    }

    public static List<EvalCase<?>> cases() {
        return List.of(EvalCase.of("Kotlin to Java",
                new ExplainSkipsTask(List.of(KOTLIN_TO_JAVA), 5),
                "adds one note to each Java focus topic, from Kotlin",
                explained -> explained.size() == 1
                        && explained.getFirst().headStart().equals(KOTLIN_TO_JAVA)
                        && explained.getFirst().coachNotes().focusNotes().size() == KOTLIN_TO_JAVA.focus().size(),
                """
                {"skills": [{"skillId": 56,
                  "focusNotes": ["A `record Point(int x, int y) {}` replaces a data class.",
                                 "A method that throws `IOException` must declare it; Kotlin never asks."],
                  "watchOut": "Java types are nullable by default."}]}
                """));
    }
}
