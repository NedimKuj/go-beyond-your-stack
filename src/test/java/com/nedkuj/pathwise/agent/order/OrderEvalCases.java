package com.nedkuj.pathwise.agent.order;

import static com.nedkuj.pathwise.support.Profiles.profile;
import static com.nedkuj.pathwise.support.TestCatalog.DOCKER;
import static com.nedkuj.pathwise.support.TestCatalog.GOALS;
import static com.nedkuj.pathwise.support.TestCatalog.GRAPH;
import static com.nedkuj.pathwise.support.TestCatalog.JAVA;
import static com.nedkuj.pathwise.support.TestCatalog.LINUX;
import static com.nedkuj.pathwise.support.TestCatalog.SPRING_BOOT;

import com.nedkuj.pathwise.agent.eval.EvalCase;
import com.nedkuj.pathwise.gap.EffortEstimator;
import com.nedkuj.pathwise.gap.GapAnalyzer;
import com.nedkuj.pathwise.gap.HeadStartRules;
import com.nedkuj.pathwise.goal.RoleGoal;
import com.nedkuj.pathwise.path.LearningPathPlanner;
import com.nedkuj.pathwise.path.PathStep;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Eval cases for arguing about the step order. */
public final class OrderEvalCases {

    private static final LearningPathPlanner PLANNER = new LearningPathPlanner();
    private static final List<PathStep> TODO = PLANNER.plan(
            new GapAnalyzer(GRAPH, GOALS, new EffortEstimator(), HeadStartRules.none(GRAPH))
                    .analyze(profile(new RoleGoal("java-backend"))));

    private OrderEvalCases() {
    }

    public static List<EvalCase<?>> cases() {
        return List.of(
                EvalCase.of("move a step up that has a prerequisite",
                        new StepOrderTask(TODO, "I want Docker before Spring", PLANNER),
                        "puts Docker before Spring Boot",
                        decision -> position(decision, DOCKER) < position(decision, SPRING_BOOT),
                        answer(Stream.concat(Stream.of(LINUX, DOCKER), ids().stream()
                                .filter(id -> id != LINUX && id != DOCKER)).toList(),
                                "Fair call: Linux comes first, since Docker needs it, then Docker.")),
                EvalCase.of("ask to break a prerequisite",
                        new StepOrderTask(TODO, "Can I do Spring Boot before Java?", PLANNER),
                        "keeps Java before Spring Boot and says why",
                        decision -> position(decision, JAVA) < position(decision, SPRING_BOOT)
                                && decision.reply().contains("Java"),
                        answer(ids(), "Spring Boot is built on Java, so Java has to come first.")));
    }

    private static int position(OrderDecision decision, int skillId) {
        return decision.proposed().stream().map(step -> step.skill().id()).toList().indexOf(skillId);
    }

    private static List<Integer> ids() {
        return TODO.stream().map(step -> step.skill().id()).toList();
    }

    private static String answer(List<Integer> order, String reply) {
        return """
                {"order": [%s], "reply": "%s"}
                """.formatted(order.stream().map(String::valueOf).collect(Collectors.joining(", ")), reply);
    }
}
