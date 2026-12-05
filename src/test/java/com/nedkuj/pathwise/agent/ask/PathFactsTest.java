package com.nedkuj.pathwise.agent.ask;

import static com.nedkuj.pathwise.agent.ask.AskFixtures.FACTS;
import static com.nedkuj.pathwise.agent.ask.AskFixtures.KOTLIN_DEVELOPER;
import static com.nedkuj.pathwise.support.TestCatalog.DOCKER;
import static com.nedkuj.pathwise.support.TestCatalog.GIT;
import static com.nedkuj.pathwise.support.TestCatalog.GRAPH;
import static com.nedkuj.pathwise.support.TestCatalog.JAVA;
import static com.nedkuj.pathwise.support.TestCatalog.KOTLIN;
import static com.nedkuj.pathwise.support.TestCatalog.REDIS;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PathFactsTest {

    @Test
    void aGoalSkillStillToLearnIsOnThePathWithItsHeadStart() {
        var fact = FACTS.about(GRAPH.get(JAVA).ref());

        assertThat(fact.standing()).isEqualTo(SkillStanding.ON_PATH);
        assertThat(fact.detail()).contains("Your goal asks for it.", "Kotlin gives you a head start of");
    }

    @Test
    void aGoalSkillAtTheLevelNeededIsCovered() {
        var fact = FACTS.about(GRAPH.get(GIT).ref());

        assertThat(fact.standing()).isEqualTo(SkillStanding.COVERED);
        assertThat(fact.standing().neededByGoal()).isTrue();
    }

    @Test
    void aSkillThePersonKnowsButTheGoalDoesNotNeedIsKnown() {
        assertThat(FACTS.about(GRAPH.get(KOTLIN).ref()).standing()).isEqualTo(SkillStanding.KNOWN);
    }

    @Test
    void aSkillNothingNeedsIsNotNeeded() {
        var fact = FACTS.about(GRAPH.get(REDIS).ref());

        assertThat(fact.standing()).isEqualTo(SkillStanding.NOT_NEEDED);
        assertThat(fact.standing().neededByGoal()).isFalse();
    }

    @Test
    void aSkillThePersonRemovedSaysSo() {
        var profile = KOTLIN_DEVELOPER.withAdjustments(KOTLIN_DEVELOPER.adjustments().withRemoved(DOCKER));
        var facts = AskFixtures.factsFor(profile);

        var fact = facts.about(GRAPH.get(DOCKER).ref());

        assertThat(fact.standing()).isEqualTo(SkillStanding.REMOVED);
        assertThat(fact.detail()).contains("you removed it");
        assertThat(facts.summary()).contains("Removed from the goal by the person: Docker");
    }

    @Test
    void aPrerequisiteSaysWhichSkillNeedsIt() {
        var prerequisite = FACTS.gap().missing().stream()
                .filter(item -> item.reason() == com.nedkuj.pathwise.gap.GapReason.PREREQUISITE)
                .findFirst()
                .orElseThrow();

        assertThat(FACTS.about(prerequisite.skill()).detail()).containsPattern("needs? it first\\.");
    }
}
