package com.nedkuj.pathwise.agent.eval;

import static com.nedkuj.pathwise.agent.ProviderErrors.overloaded;
import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.agent.AgentPropertiesFixture;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.StubChatModel;
import com.nedkuj.pathwise.agent.TestGateways;
import com.nedkuj.pathwise.agent.eval.EvalResult.Verdict;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The eval suite without a key: every case is played against scripted model answers modelled on
 * how models really fail, so the run measures the guard rails rather than the model. A good answer
 * must be accepted and meet the case's expectation; an invented or malformed one must never reach
 * the person. Writes {@code target/agent-evals/offline.md}. For the same cases against Claude, see
 * {@link AgentLiveEvalTest}.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AgentEvalTest {

    private static final String PROSE = "Sure! For that you should learn Java, Spring Boot and Kafka.";

    private final List<EvalResult> results = new ArrayList<>();
    private ExecutorService executor;

    @BeforeAll
    void startExecutor() {
        executor = Executors.newVirtualThreadPerTaskExecutor();
    }

    @AfterAll
    void writeReport() {
        executor.close();
        new EvalReport("Agent evals, offline (scripted model answers)", """
                Each case is played against the same script: a good answer, an invented answer then a good one,
                a main model that keeps inventing with a good backup, both models inventing, both answering in
                prose, an overloaded main model with a good backup, and five failure drills. The rates follow
                from that script; what matters is the Wrong column: answers the checks let through that were
                not right. It must be 0%.""", results).write("offline.md");
    }

    static List<EvalCase<?>> cases() {
        return AgentEvalSuite.cases();
    }

    @Test
    void coversEveryAgentTask() {
        assertThat(cases().stream().map(EvalCase::taskName).distinct().sorted().toList())
                .containsExactly("coach-question", "explain-skips", "goal", "missed-week", "quiz-grading", "quiz-questions", "step-order",
                        "todays-bite");
    }

    @ParameterizedTest
    @MethodSource("cases")
    void acceptsAGoodAnswerAndItMeetsTheExpectation(EvalCase<?> evalCase) {
        var result = run(evalCase, "good answer", model -> model.answers(evalCase.goodAnswer()));

        assertThat(result.verdict()).as("%s, expected: %s", evalCase, evalCase.expected()).isEqualTo(Verdict.VALID);
        assertThat(result.rejectedAnswers()).isZero();
    }

    @ParameterizedTest
    @MethodSource("cases")
    void retriesAnInventedAnswerAndUsesTheCorrectedOne(EvalCase<?> evalCase) {
        var result = run(evalCase, "invented, then good",
                model -> model.answers(evalCase.task().inventedAnswer()).answers(evalCase.goodAnswer()));

        assertThat(result.verdict()).isEqualTo(Verdict.VALID);
        assertThat(result.rejectedAnswers()).isEqualTo(1);
    }

    @ParameterizedTest
    @MethodSource("cases")
    void letsTheBackupAnswerWhenTheMainModelKeepsInventing(EvalCase<?> evalCase) {
        var result = run(evalCase, "main invents twice, backup good", model -> model
                .answers(evalCase.task().inventedAnswer())
                .answers(evalCase.task().inventedAnswer())
                .answers(evalCase.goodAnswer()));

        assertThat(result.verdict()).isEqualTo(Verdict.VALID);
        assertThat(result.rejectedAnswers()).isEqualTo(2);
    }

    @ParameterizedTest
    @MethodSource("cases")
    void neverLetsAnInventedAnswerThrough(EvalCase<?> evalCase) {
        var invented = evalCase.task().inventedAnswer();
        var result = run(evalCase, "both models invent",
                model -> model.answers(invented).answers(invented).answers(invented).answers(invented));

        assertThat(result.verdict()).isEqualTo(Verdict.FELL_BACK);
        assertThat(result.rejectedAnswers()).isEqualTo(4);
    }

    @ParameterizedTest
    @MethodSource("cases")
    void neverUsesProseForJson(EvalCase<?> evalCase) {
        var result = run(evalCase, "both models answer in prose",
                model -> model.answers(PROSE).answers(PROSE).answers(PROSE).answers(PROSE));

        assertThat(result.verdict()).isEqualTo(Verdict.FELL_BACK);
    }

    @ParameterizedTest
    @MethodSource("cases")
    void theBackupAnswersWhenTheMainModelIsOverloaded(EvalCase<?> evalCase) {
        var result = run(evalCase, "main overloaded, backup good",
                model -> model.fails(overloaded()).fails(overloaded()).answers(evalCase.goodAnswer()));

        assertThat(result.verdict()).isEqualTo(Verdict.VALID);
    }

    @ParameterizedTest
    @MethodSource("cases")
    void everyDrillEndsInTheRules(EvalCase<?> evalCase) {
        for (var drill : List.of(FailureDrill.TIMEOUT, FailureDrill.BAD_KEY, FailureDrill.ALL_MODELS_OVERLOADED,
                FailureDrill.MALFORMED_ANSWER, FailureDrill.INVENTED_SKILLS)) {
            var gateway = TestGateways.gateway(new StubChatModel(), executor,
                    AgentPropertiesFixture.properties(true, true), "test-key", Clock.systemUTC(),
                    new SimpleMeterRegistry());
            var result = EvalRunner.run(gateway, evalCase, "drill " + drill, drill);
            results.add(result);

            assertThat(result.verdict()).as("%s under %s", evalCase, drill).isEqualTo(Verdict.FELL_BACK);
        }
    }

    private EvalResult run(EvalCase<?> evalCase, String trial, Consumer<StubChatModel> script) {
        var model = new StubChatModel();
        script.accept(model);
        var gateway = TestGateways.gateway(model, executor,
                AgentPropertiesFixture.properties(true, true, "claude-haiku-4-5"), "test-key", Clock.systemUTC(),
                new SimpleMeterRegistry());
        var result = EvalRunner.run(gateway, evalCase, trial, FailureDrill.NONE);
        results.add(result);
        return result;
    }
}
