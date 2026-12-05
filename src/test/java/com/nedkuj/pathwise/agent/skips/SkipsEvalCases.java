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
                "explains Java, from Kotlin, with at least one difference",
                explained -> explained.size() == 1
                        && explained.getFirst().skill().id() == JAVA
                        && explained.getFirst().from().name().equals("Kotlin")
                        && !explained.getFirst().differences().isEmpty(),
                """
                {"skills": [{"skillId": 56,
                  "carriesOver": "You already think in JVM classes and the standard library.",
                  "differences": ["Checked exceptions: Kotlin has none", "Records instead of data classes"],
                  "watchOut": "Java types are nullable by default."}]}
                """));
    }
}
