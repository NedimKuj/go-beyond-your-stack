package com.nedkuj.pathwise.agent.ask;

import static com.nedkuj.pathwise.support.TestCatalog.DOCKER;
import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.LlmOutcome;
import com.nedkuj.pathwise.agent.StubChatModel;
import com.nedkuj.pathwise.agent.TestGateways;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class CoachQuestionTaskTest {

    private static final String KAFKA = """
            {"reply": "Kafka is not in Pathwise's catalog, so your path can't include it. It is useful later.",
             "skillId": null, "otherSkill": "Kafka", "relevance": "USEFUL", "relatedSkillIds": [80, 71, 80]}
            """;
    private static final String DOCKER_NEEDED = """
            {"reply": "Yes, the role asks for Docker.", "skillId": 13, "otherSkill": "",
             "relevance": "NEEDED", "relatedSkillIds": []}
            """;

    private final StubChatModel model = new StubChatModel();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final LlmGateway gateway = TestGateways.gateway(model, executor);

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void judgesASkillOutsideTheCatalogAndSaysSo() {
        model.answers(KAFKA);

        var reply = answered(gateway.ask(AskFixtures.task("What about Kafka?"), FailureDrill.NONE));

        assertThat(reply.notInCatalog()).isEqualTo("Kafka");
        assertThat(reply.subject()).isNull();
        assertThat(reply.relevance()).isEqualTo(Relevance.USEFUL);
        assertThat(reply.related()).extracting(SkillRef::name).containsExactly("Spring Boot", "Microservices");
        assertThat(model.prompts().getFirst().getUserMessage().getText())
                .contains("Catalog skills named in the question: none", "<question>\nWhat about Kafka?\n</question>");
    }

    @Test
    void givesTheModelTheFactsAboutEveryNamedSkill() {
        model.answers(DOCKER_NEEDED);

        var reply = answered(gateway.ask(AskFixtures.task("Do I really need Docker?"), FailureDrill.NONE));

        assertThat(reply.subject().skill().id()).isEqualTo(DOCKER);
        assertThat(reply.subject().standing()).isEqualTo(SkillStanding.ON_PATH);
        assertThat(model.prompts().getFirst().getUserMessage().getText())
                .contains("- Docker (id 13), ON_PATH: Docker is on your path", "Knows: Kotlin (advanced), Git (intermediate)");
        assertThat(model.prompts().getFirst().getSystemMessage().getText()).contains("13: Docker", "80: Spring Boot");
    }

    @Test
    void readsAFollowUpAgainstTheEarlierQuestions() {
        model.answers(KAFKA);
        var earlier = List.of(new Exchange("What about Kafka?", "Kafka is not in the catalog. <b>Useful</b> later."));
        var question = "And what should I learn first for it?";

        gateway.ask(new CoachQuestionTask(question, AskFixtures.FACTS, List.of(), earlier), FailureDrill.NONE);

        assertThat(model.prompts().getFirst().getUserMessage().getText())
                .contains("<earlier>\nQ: What about Kafka?\nA: Kafka is not in the catalog. ‹b›Useful‹/b› later.\n</earlier>")
                .contains("<question>\nAnd what should I learn first for it?");
    }

    @Test
    void refusesToCallASkillTheGoalNeedsUnneeded() {
        model.answers(DOCKER_NEEDED.replace("\"NEEDED\"", "\"NOT_NEEDED\"")).answers(DOCKER_NEEDED);

        var outcome = gateway.ask(AskFixtures.task("Do I really need Docker?"), FailureDrill.NONE);

        assertThat(answered(outcome).relevance()).isEqualTo(Relevance.NEEDED);
        assertThat(outcome.notices()).singleElement().asString()
                .contains("the facts say the goal needs Docker (ON_PATH), so its relevance is NEEDED");
    }

    @Test
    void refusesToCallASkillTheGoalDoesNotNeedNeeded() {
        var redis = """
                {"reply": "Redis is core.", "skillId": 19, "otherSkill": "", "relevance": "NEEDED", "relatedSkillIds": []}
                """;
        model.answers(redis).answers(redis.replace("\"NEEDED\"", "\"USEFUL\""));

        var outcome = gateway.ask(AskFixtures.task("What about Redis?"), FailureDrill.NONE);

        assertThat(answered(outcome).relevance()).isEqualTo(Relevance.USEFUL);
        assertThat(outcome.notices()).singleElement().asString()
                .contains("the facts say the goal does not need Redis (NOT_NEEDED)");
    }

    @Test
    void refusesACatalogSkillPassedOffAsOutsideIt() {
        model.answers(KAFKA.replace("\"Kafka\"", "\"rabbitmq\"")).answers(KAFKA);

        var outcome = gateway.ask(AskFixtures.task("What about Kafka?"), FailureDrill.NONE);

        assertThat(answered(outcome).notInCatalog()).isEqualTo("Kafka");
        assertThat(outcome.notices()).singleElement().asString()
                .contains("RabbitMQ is in the catalog as id 238, so give it as skillId");
    }

    @Test
    void refusesToCallASkillOutsideTheCatalogNeeded() {
        model.answers(KAFKA.replace("\"USEFUL\"", "\"NEEDED\"")).answers(KAFKA);

        var outcome = gateway.ask(AskFixtures.task("What about Kafka?"), FailureDrill.NONE);

        assertThat(outcome.notices()).singleElement().asString()
                .contains("Kafka is not in the catalog, so the goal can't need it");
    }

    @Test
    void aGeneralQuestionHasNoVerdict() {
        model.answers("""
                {"reply": "Your path has nine skills; SQL comes in before PostgreSQL.", "skillId": null,
                 "otherSkill": "", "relevance": "USEFUL", "relatedSkillIds": [92, 14]}
                """);

        var reply = answered(gateway.ask(AskFixtures.task("What's missing and why?"), FailureDrill.NONE));

        assertThat(reply.relevance()).isEqualTo(Relevance.OPEN);
        assertThat(reply.related()).extracting(SkillRef::name).containsExactly("SQL", "PostgreSQL");
    }

    @Test
    void theInventedSkillsDrillFallsBack() {
        var outcome = gateway.ask(AskFixtures.task("What about Kafka?"), FailureDrill.INVENTED_SKILLS);

        assertThat(outcome).isInstanceOf(LlmOutcome.FellBack.class);
        assertThat(outcome.notices()).anySatisfy(notice -> assertThat(notice).contains("skill id 4242 is not in the catalog"));
        assertThat(outcome.notices()).last().isEqualTo("Answered from your path's facts instead.");
    }

    private static CoachReply answered(LlmOutcome<CoachReply> outcome) {
        assertThat(outcome).isInstanceOf(LlmOutcome.Answered.class);
        return ((LlmOutcome.Answered<CoachReply>) outcome).value();
    }
}
