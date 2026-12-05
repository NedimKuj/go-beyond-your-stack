package com.nedkuj.pathwise.agent;

import static com.nedkuj.pathwise.support.TestCatalog.GRAPH;
import static com.nedkuj.pathwise.support.TestCatalog.JAVA;
import static com.nedkuj.pathwise.support.TestCatalog.KOTLIN;
import static com.nedkuj.pathwise.support.TestCatalog.SPRING_BOOT;
import static com.nedkuj.pathwise.support.TestCatalog.SQL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nedkuj.pathwise.agent.LlmGoalDraft.DraftSkill;
import com.nedkuj.pathwise.skill.Level;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class GoalDraftValidatorTest {

    private final GoalDraftValidator validator =
            new GoalDraftValidator(GRAPH, new AgentProperties(true, Duration.ofSeconds(1), 2, 500,
                    AgentProperties.Effort.LOW, 3, false, new AgentProperties.CircuitBreaker(3, Duration.ofSeconds(60)),
                    "", new AgentProperties.Gemini("", "gemini-3.5-flash-lite")));

    @Test
    void keepsKnownSkillsWithTheirNamesAndLevels() {
        var selection = validator.validate(new LlmGoalDraft("Java backend", List.of(
                new DraftSkill(JAVA, "advanced", "Core language"),
                new DraftSkill(SPRING_BOOT, " INTERMEDIATE ", "Main framework"))));

        assertThat(selection.summary()).isEqualTo("Java backend");
        assertThat(selection.skills()).containsExactly(
                new SuggestedSkill(JAVA, "Java", Level.ADVANCED, "Core language"),
                new SuggestedSkill(SPRING_BOOT, "Spring Boot", Level.INTERMEDIATE, "Main framework"));
        assertThat(selection.notices()).isEmpty();
    }

    @Test
    void dropsUnknownSkillsAndBadLevelsAndSaysSo() {
        var selection = validator.validate(new LlmGoalDraft("x", List.of(
                new DraftSkill(424242, "BEGINNER", "Invented"),
                new DraftSkill(SQL, "MASTER", "Not a level"),
                new DraftSkill(KOTLIN, "NONE", "Nothing to learn"),
                new DraftSkill(JAVA, "BEGINNER", "Fine"))));

        assertThat(selection.skills()).extracting(SuggestedSkill::skillId).containsExactly(JAVA);
        assertThat(selection.notices()).hasSize(3)
                .anySatisfy(notice -> assertThat(notice).contains("424242"))
                .anySatisfy(notice -> assertThat(notice).contains("SQL", "MASTER"))
                .anySatisfy(notice -> assertThat(notice).contains("Kotlin", "NONE"));
    }

    @Test
    void keepsTheHighestLevelForADuplicateAndCapsTheCount() {
        var selection = validator.validate(new LlmGoalDraft(null, List.of(
                new DraftSkill(JAVA, "BEGINNER", null),
                new DraftSkill(JAVA, "EXPERT", "Deep"),
                new DraftSkill(SPRING_BOOT, "BEGINNER", "a"),
                new DraftSkill(SQL, "BEGINNER", "b"),
                new DraftSkill(KOTLIN, "BEGINNER", "c"))));

        assertThat(selection.skills()).extracting(SuggestedSkill::skillId).containsExactly(JAVA, SPRING_BOOT, SQL);
        assertThat(selection.skills().getFirst().level()).isEqualTo(Level.EXPERT);
        assertThat(selection.summary()).isEqualTo("Mapped your goal to 3 skills.");
        assertThat(selection.notices()).containsExactly("Kept the first 3 of 4 skills from the LLM answer.");
    }

    @Test
    void rejectsAnAnswerWithNothingUsable() {
        assertThatThrownBy(() -> validator.validate(new LlmGoalDraft("x", List.of(
                        new DraftSkill(424242, "BEGINNER", "Invented")))))
                .isInstanceOf(InvalidLlmOutputException.class)
                .hasMessageContaining("none of its skills");
    }
}
