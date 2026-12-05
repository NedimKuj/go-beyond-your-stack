package com.nedkuj.pathwise.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.gap.GapReason;
import com.nedkuj.pathwise.gap.HeadStart;
import com.nedkuj.pathwise.goal.ProjectGoal;
import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.path.LearningPlan;
import com.nedkuj.pathwise.path.LearningPlanRepository;
import com.nedkuj.pathwise.path.PathChange;
import com.nedkuj.pathwise.path.PathStep;
import com.nedkuj.pathwise.path.Prerequisite;
import com.nedkuj.pathwise.path.StepOrder;
import com.nedkuj.pathwise.path.StepStatus;
import com.nedkuj.pathwise.profile.GoalAdjustments;
import com.nedkuj.pathwise.profile.Profile;
import com.nedkuj.pathwise.profile.ProfileRepository;
import com.nedkuj.pathwise.profile.SkillLevel;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillRef;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jdbc.repository.config.AbstractJdbcConfiguration;
import org.springframework.data.relational.core.mapping.event.BeforeConvertCallback;

/**
 * Only the persistence slice: repositories, our JSON column converters with the JSON mapper they use, and the id assigners, on the
 * in-memory database from the test configuration. Each test rolls back.
 */
@DataJdbcTest(includeFilters = @ComponentScan.Filter(
        type = FilterType.ASSIGNABLE_TYPE,
        classes = {AbstractJdbcConfiguration.class, BeforeConvertCallback.class}))
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(JacksonAutoConfiguration.class)
class PersistenceRoundTripTest {

    @Autowired
    private ProfileRepository profiles;

    @Autowired
    private LearningPlanRepository plans;

    @Test
    void profileComesBackExactlyAsSaved() {
        var goal = new ProjectGoal("Expense tracker", List.of(new Requirement(80, Level.INTERMEDIATE)));
        var adjustments = GoalAdjustments.none().withAdded(new Requirement(19, Level.BEGINNER)).withRemoved(233);
        var saved = profiles.save(new Profile(
                null, "Round Trip", 4,
                List.of(new SkillLevel(124, Level.ADVANCED, 4), new SkillLevel(92, Level.BEGINNER, 1)),
                goal, adjustments, 12));

        assertThat(saved.id()).isNotNull();
        assertThat(profiles.findById(saved.id())).contains(saved);
    }

    @Test
    void planComesBackWithStepsPrerequisitesLastChangeAndOrder() {
        var profile = profiles.save(new Profile(
                null, "Planner", 0, List.of(), new ProjectGoal("API", List.of(new Requirement(80, Level.BEGINNER))),
                GoalAdjustments.none(), 8));
        var java = new SkillRef(56, "Java");
        var done = new PathStep(java, Level.NONE, Level.BEGINNER, GapReason.PREREQUISITE, 20, List.of(),
                StepStatus.DONE, Instant.parse("2026-12-05T10:00:00Z"),
                new HeadStart(java, new SkillRef(124, "Kotlin"), Level.ADVANCED, 8, 12, false, "Same JVM",
                        List.of("Collections"), List.of("Records")));
        var todo = new PathStep(new SkillRef(80, "Spring Boot"), Level.NONE, Level.BEGINNER, GapReason.GOAL, 20,
                List.of(new Prerequisite(56, "Java")), StepStatus.TODO, null, null);
        var change = new PathChange("Goal changed", Instant.parse("2026-12-05T11:00:00Z"),
                List.of(java), List.of(), List.of(), 10, 40, 2, 5);

        var order = new StepOrder(List.of(80), Instant.parse("2026-12-05T12:00:00Z"));

        var saved = plans.save(new LearningPlan(null, profile.id(), List.of(done, todo), 8, change, order));

        assertThat(plans.findByProfileId(profile.id())).contains(saved);
    }
}
