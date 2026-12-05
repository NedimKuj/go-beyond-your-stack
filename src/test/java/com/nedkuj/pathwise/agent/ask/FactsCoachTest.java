package com.nedkuj.pathwise.agent.ask;

import static com.nedkuj.pathwise.agent.ask.AskFixtures.FACTS;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FactsCoachTest {

    @Test
    void saysWhereANamedSkillStands() {
        var reply = answer("Why is Docker on my path?");

        assertThat(reply.subject().standing()).isEqualTo(SkillStanding.ON_PATH);
        assertThat(reply.relevance()).isEqualTo(Relevance.NEEDED);
        assertThat(reply.reply()).startsWith("Docker is on your path").contains("Your goal asks for it.");
    }

    @Test
    void leavesTheVerdictOpenForASkillTheGoalDoesNotNeed() {
        var reply = answer("What about Redis?");

        assertThat(reply.subject().standing()).isEqualTo(SkillStanding.NOT_NEEDED);
        assertThat(reply.relevance()).isEqualTo(Relevance.OPEN);
        assertThat(reply.reply()).contains("Redis is not on your path");
    }

    @Test
    void saysASkillOutsideTheCatalogCannotBeJudgedWithoutClaude() {
        var reply = answer("What about Kafka?");

        assertThat(reply.notInCatalog()).isEqualTo("Kafka");
        assertThat(reply.subject()).isNull();
        assertThat(reply.reply()).startsWith("Kafka is not in Pathwise's skill catalog");
    }

    @Test
    void sumsUpThePathForAQuestionThatNamesNoSkill() {
        var reply = answer("What's missing and why?");

        assertThat(reply.notInCatalog()).isNull();
        assertThat(reply.relevance()).isEqualTo(Relevance.OPEN);
        assertThat(reply.reply()).startsWith("Your path has").contains("because other skills on the path build on");
    }

    private static CoachReply answer(String question) {
        return FactsCoach.answer(question, FACTS, CoachQuestionTask.mentionedIn(question, FACTS));
    }
}
