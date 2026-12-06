package com.nedkuj.pathwise.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import com.nedkuj.pathwise.agent.AgentAnswer;
import com.nedkuj.pathwise.agent.AgentProperties;
import com.nedkuj.pathwise.agent.AnswerSource;
import com.nedkuj.pathwise.agent.CircuitState;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.FallbackReason;
import com.nedkuj.pathwise.agent.GoalInterpretation;
import com.nedkuj.pathwise.agent.GoalInterpreter;
import com.nedkuj.pathwise.agent.ModelHealth;
import com.nedkuj.pathwise.agent.health.ResilienceMonitor;
import com.nedkuj.pathwise.agent.health.ResilienceReport;
import com.nedkuj.pathwise.agent.health.ResilienceReport.Miss;
import com.nedkuj.pathwise.agent.health.ResilienceReport.ModelPanel;
import com.nedkuj.pathwise.agent.health.ResilienceReport.Tally;
import com.nedkuj.pathwise.agent.health.ResilienceReport.TaskTally;
import com.nedkuj.pathwise.goal.ProjectGoal;
import com.nedkuj.pathwise.agent.TokenLedger;
import com.nedkuj.pathwise.agent.health.ResilienceReport.Spend;
import com.nedkuj.pathwise.agent.health.ResilienceReport.TaskSpend;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** The resilience panel's web layer alone, on a fixed report, with the drills of the demo profile. */
@WebMvcTest(controllers = ResilienceUiController.class, properties = "pathwise.agent.drills=true")
// The web UI's controller advice is part of every MVC slice and reads the failure-drill setting.
@EnableConfigurationProperties(AgentProperties.class)
class ResilienceUiControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-07T09:00:00Z");

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private ResilienceMonitor monitor;

    @MockitoBean
    private GoalInterpreter interpreter;

    @BeforeEach
    void report() {
        given(monitor.report()).willReturn(new ResilienceReport(
                NOW,
                new Tally(8, 1, 1),
                List.of(new TaskTally("goal", new Tally(8, 1, 1))),
                List.of(
                        new ModelPanel(new ModelHealth(AnswerSource.LLM, "claude-haiku-5-5", CircuitState.OPEN, 3,
                                Duration.ofSeconds(42)), 14, 8, 900, 2400),
                        new ModelPanel(new ModelHealth(AnswerSource.BACKUP_LLM, "claude-haiku-4-5",
                                CircuitState.CLOSED, 0, Duration.ZERO), 1, 1, 700, 700)),
                List.of(new Miss(FallbackReason.TIMEOUT, 2)),
                List.of(new AgentAnswer(NOW.minusSeconds(5), "goal", AnswerSource.BACKUP_LLM, "claude-haiku-4-5",
                        FallbackReason.TIMEOUT, 8600, FailureDrill.TIMEOUT,
                        List.of("LLM attempt 1 of 2 failed: no answer within 8 seconds."))),
                new Spend(List.of(new TaskSpend("goal", 12_000, 3_000, new BigDecimal("0.0027"), true)),
                        new TaskSpend("all", 12_000, 3_000, new BigDecimal("0.0027"), true),
                        new TokenLedger.DailySpend(LocalDate.parse("2026-12-07"), 15_000, 100_000))));
    }

    @Test
    void showsEachTierWithItsBreaker() {
        assertThat(mvc.get().uri("/agent"))
                .hasStatusOk()
                .bodyText()
                .contains("claude-haiku-5-5", "Paused 42 s", "claude-haiku-4-5", "Breaker closed", "Built-in rules")
                .contains("90%", "10%")
                .contains("Timed out", "Model too slow (timeout)", "8600 ms · 5 s ago")
                .contains("LLM attempt 1 of 2 failed: no answer within 8 seconds.");
    }

    @Test
    void showsTheTokensEachTaskSpentAndTodaysBudget() {
        assertThat(mvc.get().uri("/agent"))
                .hasStatusOk()
                .bodyText()
                .contains("Tokens and cost", "15,000 tokens · $0.0027", "12,000 in · 3,000 out")
                .contains("Today: 15,000 of 100,000 tokens.");
    }

    @Test
    void thePanelPollsItself() {
        assertThat(mvc.get().uri("/agent/panel"))
                .hasStatusOk()
                .bodyText()
                .contains("id=\"health-panel\"", "hx-trigger=\"every 2s\"")
                .doesNotContain("<html");
    }

    @Test
    void aTestQuestionRunsTheDrillAndSaysWhoAnswered() {
        given(interpreter.interpret(ResilienceUiController.TEST_GOAL, FailureDrill.OVERLOADED)).willReturn(
                new GoalInterpretation(ResilienceUiController.TEST_GOAL, AnswerSource.BACKUP_LLM, "claude-haiku-4-5",
                        FallbackReason.PROVIDER_ERROR, "A Spring backend role.", List.of(),
                        new ProjectGoal(ResilienceUiController.TEST_GOAL, List.of()), List.of(), 1200));

        assertThat(mvc.post().uri("/agent/test-question").param("drill", "OVERLOADED"))
                .hasStatus(HttpStatus.OK)
                .bodyText()
                .contains("The backup model answered", "claude-haiku-4-5 mapped it in 1200 ms");
        then(interpreter).should().interpret(ResilienceUiController.TEST_GOAL, FailureDrill.OVERLOADED);
    }

    @Test
    void anUnknownDrillIsABadRequest() {
        assertThat(mvc.post().uri("/agent/test-question").param("drill", "METEOR")).hasStatus(HttpStatus.BAD_REQUEST);
    }
}
