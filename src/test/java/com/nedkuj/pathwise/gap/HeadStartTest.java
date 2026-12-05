package com.nedkuj.pathwise.gap;

import static com.nedkuj.pathwise.support.Profiles.experiencedProfile;
import static com.nedkuj.pathwise.support.Profiles.profile;
import static com.nedkuj.pathwise.support.TestCatalog.CSHARP;
import static com.nedkuj.pathwise.support.TestCatalog.GOALS;
import static com.nedkuj.pathwise.support.TestCatalog.GRAPH;
import static com.nedkuj.pathwise.support.TestCatalog.HEAD_STARTS;
import static com.nedkuj.pathwise.support.TestCatalog.JAVA;
import static com.nedkuj.pathwise.support.TestCatalog.KOTLIN;
import static com.nedkuj.pathwise.support.TestCatalog.MYSQL;
import static com.nedkuj.pathwise.support.TestCatalog.POSTGRESQL;
import static com.nedkuj.pathwise.support.TestCatalog.SPRING_BOOT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nedkuj.pathwise.goal.StackGoal;
import com.nedkuj.pathwise.profile.SkillLevel;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.UnknownSkillException;
import java.util.List;
import org.junit.jupiter.api.Test;

class HeadStartTest {

    private final EffortEstimator effort = new EffortEstimator();
    private final GapAnalyzer analyzer = new GapAnalyzer(GRAPH, GOALS, effort, HEAD_STARTS);

    @Test
    void kotlinShortensJavaAndSaysWhatToSkip() {
        var gap = analyzer.analyze(profile(
                new StackGoal(JAVA, Level.ADVANCED),
                new SkillLevel(KOTLIN, Level.ADVANCED, 3)));

        // Java: 20 base hours. Plain NONE -> ADVANCED is 6 units = 120 h.
        // Kotlin starts you at BEGINNER, then saves 40% of the 5 units left: 100 h * 0.6 = 60 h.
        var java = gap.missing().getFirst();
        assertThat(java.estimatedHours()).isEqualTo(60);
        assertThat(java.headStart())
                .returns(KOTLIN, headStart -> headStart.from().id())
                .returns(60, HeadStart::hoursSaved)
                .returns(60, HeadStart::hoursLeft)
                .returns(false, HeadStart::skipped);
        assertThat(java.headStart().skip()).isNotEmpty();
        assertThat(java.headStart().focus()).contains("Checked exceptions");
        assertThat(gap.hoursSaved()).isEqualTo(60);
        assertThat(gap.totalHours()).isEqualTo(60);
    }

    @Test
    void aHeadStartThatReachesTheTargetSkipsTheStep() {
        var gap = analyzer.analyze(profile(
                new StackGoal(SPRING_BOOT, Level.BEGINNER),
                new SkillLevel(KOTLIN, Level.INTERMEDIATE, 2)));

        // Spring Boot at BEGINNER needs Java at BEGINNER, which Kotlin already counts as
        assertThat(gap.missing()).extracting(item -> item.skill().id()).containsExactly(SPRING_BOOT);
        assertThat(gap.missing().getFirst().prerequisites()).isEmpty();
        assertThat(gap.skipped()).singleElement()
                .returns(JAVA, headStart -> headStart.skill().id())
                .returns(20, HeadStart::hoursSaved)
                .returns(0, HeadStart::hoursLeft);
    }

    @Test
    void knowingTheRelatedSkillTooLittleGivesNoHeadStart() {
        var gap = analyzer.analyze(profile(
                new StackGoal(JAVA, Level.INTERMEDIATE),
                new SkillLevel(KOTLIN, Level.BEGINNER, 0)));

        assertThat(gap.headStarts()).isEmpty();
        assertThat(gap.missing().getFirst().headStart()).isNull();
    }

    @Test
    void theBiggestSavingWinsWhenSeveralSkillsHelp() {
        var gap = analyzer.analyze(profile(
                new StackGoal(JAVA, Level.ADVANCED),
                new SkillLevel(CSHARP, Level.ADVANCED, 5),
                new SkillLevel(KOTLIN, Level.INTERMEDIATE, 1)));

        // Kotlin saves 40%, C# 35%
        assertThat(gap.missing().getFirst().headStart().from().id()).isEqualTo(KOTLIN);
    }

    @Test
    void experienceAndHeadStartsAddUp() {
        var plain = analyzer.analyze(experiencedProfile(
                6, new StackGoal(POSTGRESQL, Level.ADVANCED), new SkillLevel(92, Level.EXPERT, 6)));
        var withMysql = analyzer.analyze(experiencedProfile(
                6, new StackGoal(POSTGRESQL, Level.ADVANCED), new SkillLevel(92, Level.EXPERT, 6),
                new SkillLevel(MYSQL, Level.ADVANCED, 6)));

        assertThat(withMysql.totalHours()).isLessThan(plain.totalHours());
        assertThat(withMysql.totalHours() + withMysql.hoursSaved()).isEqualTo(plain.totalHours());
    }

    @Test
    void rulesMustNameKnownSkillsAndSaveAtMostNinetyPercent() {
        var unknown = new HeadStartRule(9999, Level.BEGINNER, JAVA, Level.NONE, 10, "", List.of(), List.of());
        var greedy = new HeadStartRule(KOTLIN, Level.BEGINNER, JAVA, Level.NONE, 95, "", List.of(), List.of());

        assertThatThrownBy(() -> new HeadStartRules(List.of(unknown), GRAPH)).isInstanceOf(UnknownSkillException.class);
        assertThatIllegalArgumentException().isThrownBy(() -> new HeadStartRules(List.of(greedy), GRAPH));
    }
}
