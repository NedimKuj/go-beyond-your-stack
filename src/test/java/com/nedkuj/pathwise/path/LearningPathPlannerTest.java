package com.nedkuj.pathwise.path;

import static com.nedkuj.pathwise.support.Profiles.profile;
import static com.nedkuj.pathwise.support.TestCatalog.API;
import static com.nedkuj.pathwise.support.TestCatalog.DOCKER;
import static com.nedkuj.pathwise.support.TestCatalog.GIT;
import static com.nedkuj.pathwise.support.TestCatalog.LINUX;
import static com.nedkuj.pathwise.support.TestCatalog.GOALS;
import static com.nedkuj.pathwise.support.TestCatalog.GRAPH;
import static com.nedkuj.pathwise.support.TestCatalog.JAVA;
import static com.nedkuj.pathwise.support.TestCatalog.REST_API;
import static com.nedkuj.pathwise.support.TestCatalog.SPRING_BOOT;
import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.gap.EffortEstimator;
import com.nedkuj.pathwise.gap.GapAnalyzer;
import com.nedkuj.pathwise.gap.HeadStartRules;
import com.nedkuj.pathwise.goal.RoleGoal;
import com.nedkuj.pathwise.goal.StackGoal;
import com.nedkuj.pathwise.skill.Level;
import java.util.List;
import org.junit.jupiter.api.Test;

class LearningPathPlannerTest {

    private final GapAnalyzer analyzer = new GapAnalyzer(GRAPH, GOALS, new EffortEstimator(), HeadStartRules.none(GRAPH));
    private final LearningPathPlanner planner = new LearningPathPlanner();

    @Test
    void prerequisitesComeFirst() {
        var steps = planner.plan(analyzer.analyze(profile(new StackGoal(SPRING_BOOT, Level.INTERMEDIATE))));

        assertThat(steps).extracting(step -> step.skill().id()).containsExactly(JAVA, SPRING_BOOT);
        assertThat(steps).allMatch(step -> step.status() == StepStatus.TODO);
    }

    @Test
    void everyStepFollowsAllItsPrerequisitesForAWholeRole() {
        var gap = analyzer.analyze(profile(new RoleGoal("java-backend")));
        var steps = planner.plan(gap);

        assertThat(steps).hasSameSizeAs(gap.missing());
        List<Integer> order = steps.stream().map(step -> step.skill().id()).toList();
        for (var step : steps) {
            for (var prerequisite : step.prerequisites()) {
                assertThat(order.indexOf(prerequisite.id()))
                        .as("%s before %s", prerequisite.name(), step.skill().name())
                        .isLessThan(order.indexOf(step.skill().id()));
            }
        }
        assertThat(order.indexOf(API)).isLessThan(order.indexOf(REST_API));
    }

    @Test
    void stepsCarryTheGapEstimates() {
        var gap = analyzer.analyze(profile(new StackGoal(SPRING_BOOT, Level.INTERMEDIATE)));

        assertThat(planner.plan(gap).stream().mapToInt(PathStep::estimatedHours).sum()).isEqualTo(gap.totalHours());
    }

    @Test
    void aPreferredStepMovesUpAndBringsWhatItNeeds() {
        var gap = analyzer.analyze(profile(new RoleGoal("java-backend")));

        var steps = planner.plan(gap, List.of(DOCKER));

        assertThat(steps).extracting(step -> step.skill().id()).startsWith(LINUX, DOCKER);
    }

    @Test
    void aPreferenceNeverPutsAStepBeforeItsPrerequisites() {
        var todo = planner.plan(analyzer.analyze(profile(new RoleGoal("java-backend"))));

        var arranged = planner.arrange(todo, List.of(SPRING_BOOT, JAVA));

        assertThat(arranged).extracting(step -> step.skill().id()).startsWith(JAVA, SPRING_BOOT);
    }

    @Test
    void reportsEveryProblemWithAnOrder() {
        var todo = planner.plan(analyzer.analyze(profile(new StackGoal(SPRING_BOOT, Level.INTERMEDIATE))));

        assertThat(planner.problemsWith(todo, List.of(SPRING_BOOT, JAVA)))
                .containsExactly("Spring Boot comes before Java, which it needs");
        assertThat(planner.problemsWith(todo, List.of(JAVA, JAVA, GIT)))
                .containsExactly("Java is listed twice", "%d is not a step still to do".formatted(GIT),
                        "Spring Boot is left out");
        assertThat(planner.problemsWith(todo, List.of(JAVA, SPRING_BOOT))).isEmpty();
    }
}
