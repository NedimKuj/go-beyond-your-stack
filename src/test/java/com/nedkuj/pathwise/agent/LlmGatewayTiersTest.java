package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.core.JsonValue;
import com.anthropic.core.http.Headers;
import com.anthropic.errors.OverloadedException;
import com.anthropic.errors.UnauthorizedException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The gateway's tiers: the main model, then the backup model, then the caller's own rules. */
class LlmGatewayTiersTest {

    private static final String BACKUP = "claude-haiku-4-5";
    private static final String GOOD = "{\"word\": \"record\"}";
    private static final String INVENTED = "{\"word\": \"invented\"}";

    private final StubChatModel model = new StubChatModel();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final MutableClock clock = new MutableClock();
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void theMainModelAnswersWhenItCan() {
        model.answers(GOOD);

        var outcome = gateway(true).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome).isEqualTo(new LlmOutcome.Answered<>(
                "record", AnswerSource.LLM, TestGateways.MAIN_MODEL, null, List.of(), outcome.durationMillis()));
        assertThat(model.prompts()).singleElement()
                .satisfies(prompt -> assertThat(prompt.getOptions().getModel()).isEqualTo(TestGateways.MAIN_MODEL));
    }

    @Test
    void theBackupModelAnswersWhenTheMainOneIsOverloaded() {
        model.fails(overloaded()).fails(overloaded()).answers(GOOD);

        var outcome = gateway(true).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.Answered.class, answered -> {
            assertThat(answered.value()).isEqualTo("record");
            assertThat(answered.source()).isEqualTo(AnswerSource.BACKUP_LLM);
            assertThat(answered.model()).isEqualTo(BACKUP);
            assertThat(answered.missedBecause()).isEqualTo(FallbackReason.PROVIDER_ERROR);
        });
        assertThat(model.prompts()).extracting(prompt -> prompt.getOptions().getModel())
                .containsExactly(TestGateways.MAIN_MODEL, TestGateways.MAIN_MODEL, BACKUP);
        assertThat(outcome.provenance().byLlm()).isTrue();
        assertThat(outcome.provenance().byBackup()).isTrue();
        assertThat(meters.get("pathwise.agent.answers").tag("source", "backup_llm").tag("reason", "provider_error")
                .counter().count()).isEqualTo(1);
    }

    @Test
    void theBackupModelGetsAChanceWhenTheMainOneKeepsInventing() {
        model.answers(INVENTED).answers(INVENTED).answers(GOOD);

        var outcome = gateway(true).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.BACKUP_LLM);
        assertThat(outcome.provenance().fallbackReason()).isEqualTo(FallbackReason.INVALID_ANSWER);
        assertThat(outcome.notices()).hasSize(2).allSatisfy(notice -> assertThat(notice).contains("not a real word"));
    }

    @Test
    void aRejectedKeyGoesStraightToTheRulesSinceEveryModelSharesTheKey() {
        model.fails(unauthorized());

        var outcome = gateway(true).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome).isInstanceOfSatisfying(LlmOutcome.FellBack.class,
                fellBack -> assertThat(fellBack.reason()).isEqualTo(FallbackReason.REJECTED));
        assertThat(model.prompts()).hasSize(1);
    }

    @Test
    void theRulesAnswerWithTheMainModelsReasonWhenBothModelsFail() {
        model.fails(overloaded()).fails(overloaded()).fails(overloaded()).fails(overloaded());

        var outcome = gateway(true).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.FALLBACK);
        assertThat(outcome.provenance().fallbackReason()).isEqualTo(FallbackReason.PROVIDER_ERROR);
        assertThat(outcome.notices()).hasSize(5);
        assertThat(outcome.notices().get(2)).startsWith("Backup model claude-haiku-4-5: LLM attempt 1 of 2 failed");
        assertThat(outcome.notices()).last().isEqualTo("Used the word list instead.");
    }

    @Test
    void eachModelHasItsOwnCircuitBreaker() {
        var gateway = gateway(true);
        for (int i = 0; i < 3; i++) {
            model.fails(overloaded()).fails(overloaded()).answers(GOOD);
            gateway.ask(new WordTask(), FailureDrill.NONE);
        }
        model.answers(GOOD);

        var outcome = gateway.ask(new WordTask(), FailureDrill.NONE);

        assertThat(gateway.breakerFor(AnswerSource.LLM).orElseThrow().state()).isEqualTo(LlmCircuitBreaker.State.OPEN);
        assertThat(gateway.breakerFor(AnswerSource.BACKUP_LLM).orElseThrow().state())
                .isEqualTo(LlmCircuitBreaker.State.CLOSED);
        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.BACKUP_LLM);
        assertThat(outcome.provenance().fallbackReason()).isEqualTo(FallbackReason.CIRCUIT_OPEN);
        assertThat(model.prompts()).last()
                .satisfies(prompt -> assertThat(prompt.getOptions().getModel()).isEqualTo(BACKUP));
    }

    @Test
    void aDrillHitsOnlyTheMainModelSoTheBackupCanShowItTakesOver() {
        model.answers(GOOD);

        var outcome = gateway(true).ask(new WordTask(), FailureDrill.OVERLOADED);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.BACKUP_LLM);
        assertThat(model.prompts()).singleElement()
                .satisfies(prompt -> assertThat(prompt.getOptions().getModel()).isEqualTo(BACKUP));
    }

    @Test
    void theAllModelsDrillTakesDownTheBackupToo() {
        var outcome = gateway(true).ask(new WordTask(), FailureDrill.ALL_MODELS_OVERLOADED);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.FALLBACK);
        assertThat(outcome.notices()).hasSize(5).last().isEqualTo("Used the word list instead.");
        assertThat(model.prompts()).isEmpty();
    }

    @Test
    void withoutABackupModelTheRulesAnswerRightAfterTheMainModel() {
        model.fails(overloaded()).fails(overloaded());

        var outcome = gateway(false).ask(new WordTask(), FailureDrill.NONE);

        assertThat(outcome.provenance().source()).isEqualTo(AnswerSource.FALLBACK);
        assertThat(model.prompts()).hasSize(2);
    }

    private LlmGateway gateway(boolean withBackup) {
        var properties = AgentPropertiesFixture.properties(true, true, withBackup ? BACKUP : "");
        return TestGateways.gateway(model, executor, properties, "test-key", clock, meters);
    }

    private static OverloadedException overloaded() {
        return OverloadedException.builder()
                .statusCode(529)
                .headers(Headers.builder().build())
                .body(error("overloaded_error", "Overloaded"))
                .build();
    }

    private static UnauthorizedException unauthorized() {
        return UnauthorizedException.builder()
                .headers(Headers.builder().build())
                .body(error("authentication_error", "invalid x-api-key"))
                .build();
    }

    private static JsonValue error(String type, String message) {
        return JsonValue.from(Map.of("type", "error", "error", Map.of("type", type, "message", message)));
    }

    /** The smallest task there is: name one word, and never the word {@code invented}. */
    record WordAnswer(String word) {
    }

    private static final class WordTask implements LlmTask<WordAnswer, String> {

        @Override
        public String name() {
            return "word";
        }

        @Override
        public Class<WordAnswer> answerType() {
            return WordAnswer.class;
        }

        @Override
        public String instructions() {
            return "Name one Java keyword.";
        }

        @Override
        public String input() {
            return "<request>any</request>";
        }

        @Override
        public String check(WordAnswer answer) {
            if ("invented".equals(answer.word())) {
                throw new InvalidLlmOutputException("\"invented\" is not a real word");
            }
            return answer.word();
        }

        @Override
        public String inventedAnswer() {
            return INVENTED;
        }

        @Override
        public String fallbackNote() {
            return "Used the word list instead.";
        }
    }
}
