package com.nedkuj.pathwise.gap;

import static com.nedkuj.pathwise.support.Profiles.experiencedProfile;
import static com.nedkuj.pathwise.support.Profiles.profile;
import static com.nedkuj.pathwise.support.TestCatalog.API;
import static com.nedkuj.pathwise.support.TestCatalog.GIT;
import static com.nedkuj.pathwise.support.TestCatalog.GOALS;
import static com.nedkuj.pathwise.support.TestCatalog.GRAPH;
import static com.nedkuj.pathwise.support.TestCatalog.JAVA;
import static com.nedkuj.pathwise.support.TestCatalog.LINUX;
import static com.nedkuj.pathwise.support.TestCatalog.REDIS;
import static com.nedkuj.pathwise.support.TestCatalog.SPRING_BOOT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.goal.RoleGoal;
import com.nedkuj.pathwise.goal.StackGoal;
import com.nedkuj.pathwise.profile.SkillLevel;
import com.nedkuj.pathwise.skill.Level;
import org.junit.jupiter.api.Test;

class GapAnalyzerTest {

    private final GapAnalyzer analyzer = new GapAnalyzer(GRAPH, GOALS, new EffortEstimator(), HeadStartRules.none(GRAPH));

    @Test
    void stackGoalPullsInPrerequisitesAtTheRightLevel() {
        var gap = analyzer.analyze(profile(new StackGoal(SPRING_BOOT, Level.ADVANCED)));

        assertThat(gap.missing())
                .extracting(item -> item.skill().id(), GapItem::targetLevel, GapItem::reason)
                .containsExactly(
                        tuple(SPRING_BOOT, Level.ADVANCED, GapReason.GOAL),
                        tuple(JAVA, Level.INTERMEDIATE, GapReason.PREREQUISITE));
        assertThat(gap.missing().getFirst().prerequisites()).extracting("id").containsExactly(JAVA);
    }

    @Test
    void skillsAlreadyKnownWellEnoughAreCovered() {
        var gap = analyzer.analyze(profile(
                new StackGoal(SPRING_BOOT, Level.INTERMEDIATE),
                new SkillLevel(JAVA, Level.ADVANCED, 4)));

        assertThat(gap.missing()).extracting(item -> item.skill().id()).containsExactly(SPRING_BOOT);
        assertThat(gap.missing().getFirst().prerequisites()).isEmpty();
        assertThat(gap.covered()).extracting(covered -> covered.skill().id()).containsExactly(JAVA);
    }

    @Test
    void hoursCoverOnlyTheLevelsStillToGo() {
        var gap = analyzer.analyze(profile(
                new StackGoal(JAVA, Level.ADVANCED),
                new SkillLevel(JAVA, Level.BEGINNER, 1)));

        // Java base hours 20, BEGINNER (1) to ADVANCED (6) is 5 units
        assertThat(gap.missing()).singleElement().returns(100, GapItem::estimatedHours);
        assertThat(gap.totalHours()).isEqualTo(100);
    }

    @Test
    void experienceShortensEstimates() {
        var junior = analyzer.analyze(profile(new StackGoal(JAVA, Level.BEGINNER)));
        var senior = analyzer.analyze(experiencedProfile(8, new StackGoal(JAVA, Level.BEGINNER)));

        assertThat(senior.totalHours()).isLessThan(junior.totalHours());
    }

    @Test
    void handAddedSkillsJoinAndRemovedSkillsLeaveTheGap() {
        var base = profile(new RoleGoal("java-backend"));
        var adjusted = base.withAdjustments(base.adjustments()
                .withAdded(new Requirement(REDIS, Level.BEGINNER))
                .withRemoved(GIT)
                .withRemoved(API));

        var gap = analyzer.analyze(adjusted);

        assertThat(gap.missing())
                .extracting(item -> item.skill().id())
                .contains(REDIS)
                .doesNotContain(GIT, API);
        assertThat(gap.missing())
                .filteredOn(item -> item.skill().id() == REDIS)
                .singleElement()
                .returns(GapReason.ADDED, GapItem::reason);
    }

    @Test
    void transitivePrerequisitesAreIncluded() {
        var gap = analyzer.analyze(profile(new RoleGoal("java-backend")));

        // Docker needs Linux, which no role requirement names directly
        assertThat(gap.missing())
                .filteredOn(item -> item.skill().id() == LINUX)
                .singleElement()
                .returns(GapReason.PREREQUISITE, GapItem::reason);
    }
}
