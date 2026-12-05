package com.nedkuj.pathwise.agent.recovery;

import static com.nedkuj.pathwise.support.Profiles.profile;
import static com.nedkuj.pathwise.support.TestCatalog.GOALS;
import static com.nedkuj.pathwise.support.TestCatalog.GRAPH;

import com.nedkuj.pathwise.agent.eval.EvalCase;
import com.nedkuj.pathwise.gap.EffortEstimator;
import com.nedkuj.pathwise.gap.GapAnalyzer;
import com.nedkuj.pathwise.gap.HeadStartRules;
import com.nedkuj.pathwise.goal.RoleGoal;
import com.nedkuj.pathwise.path.LearningPathPlanner;
import com.nedkuj.pathwise.profile.Profile;
import java.util.List;

/** Eval cases for recovering a missed week. */
public final class RecoveryEvalCases {

    private static final GapAnalyzer ANALYZER =
            new GapAnalyzer(GRAPH, GOALS, new EffortEstimator(), HeadStartRules.none(GRAPH));
    private static final Profile PROFILE = profile(new RoleGoal("java-backend"));
    private static final RecoveryOptions OPTIONS = new RecoveryOptions(
            PROFILE, new LearningPathPlanner().plan(ANALYZER.analyze(PROFILE)), ANALYZER);

    private RecoveryEvalCases() {
    }

    public static List<EvalCase<?>> cases() {
        return List.of(EvalCase.of("one missed week on the Java backend path",
                new RecoveryTask(OPTIONS, 1, "Work was busy, I want to keep the core of the role"),
                "wins hours back and keeps Java and Spring Boot",
                draft -> OPTIONS.hoursWith(draft.actions()) < OPTIONS.hoursNow()
                        && draft.actions().stream().noneMatch(action -> action.kind() == RecoveryKind.DROP
                                && (action.skill().id() == 56 || action.skill().id() == 80)),
                """
                {"actions": [{"skillId": 71, "action": "DROP", "level": "", "why": "Least core to the role."}],
                 "message": "Drop Microservices for now; the rest of the role stays."}
                """));
    }
}
