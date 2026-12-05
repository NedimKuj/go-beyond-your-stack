package com.nedkuj.pathwise.agent;

import static com.nedkuj.pathwise.support.TestCatalog.GRAPH;
import static com.nedkuj.pathwise.support.TestCatalog.JAVA;
import static com.nedkuj.pathwise.support.TestCatalog.KOTLIN;
import static com.nedkuj.pathwise.support.TestCatalog.ROLES;
import static com.nedkuj.pathwise.support.TestCatalog.SPRING_BOOT;
import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.skill.Level;
import org.junit.jupiter.api.Test;

class KeywordGoalMatcherTest {

    private final KeywordGoalMatcher matcher = new KeywordGoalMatcher(GRAPH, ROLES);

    @Test
    void picksTheBestRoleTemplateAndAddsNamedSkills() {
        var selection = matcher.match("Backend developer at a fintech, coming from Kotlin").orElseThrow();

        assertThat(selection.summary()).isEqualTo("Matched the Java backend developer template, plus 1 skill named in your goal.");
        assertThat(selection.skills())
                .extracting(SuggestedSkill::requirement)
                .containsAll(ROLES.get("java-backend").requirements())
                .contains(new Requirement(KOTLIN, Level.INTERMEDIATE));
        assertThat(selection.skills()).filteredOn(skill -> skill.skillId() == KOTLIN)
                .singleElement()
                .extracting(SuggestedSkill::reason)
                .isEqualTo("Named in your goal");
    }

    @Test
    void namedSkillsSteerTheRoleChoice() {
        var selection = matcher.match("I want to build LLM agents with RAG and LangChain").orElseThrow();

        assertThat(selection.summary()).startsWith("Matched the AI engineer template");
    }

    @Test
    void namedSkillKeepsTheRoleLevelWhenTheRoleAlsoNeedsIt() {
        var selection = matcher.match("Java and Spring Boot backend").orElseThrow();

        assertThat(selection.skills()).filteredOn(skill -> skill.skillId() == SPRING_BOOT)
                .singleElement()
                .extracting(SuggestedSkill::level)
                .isEqualTo(Level.ADVANCED);
    }

    @Test
    void matchesWholeWordsOnly() {
        var selection = matcher.match("Ship JavaScript widgets").orElseThrow();

        assertThat(selection.skills()).extracting(SuggestedSkill::skillId).doesNotContain(JAVA);
    }

    @Test
    void findsNothingInUnrelatedText() {
        assertThat(matcher.match("become a better baker")).isEmpty();
    }
}
