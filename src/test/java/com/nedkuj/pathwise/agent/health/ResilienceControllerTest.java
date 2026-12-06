package com.nedkuj.pathwise.agent.health;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.nedkuj.pathwise.agent.AgentProperties;
import com.nedkuj.pathwise.agent.AnswerSource;
import com.nedkuj.pathwise.agent.CircuitState;
import com.nedkuj.pathwise.agent.ModelHealth;
import com.nedkuj.pathwise.agent.health.ResilienceReport.ModelPanel;
import com.nedkuj.pathwise.agent.health.ResilienceReport.Tally;
import com.nedkuj.pathwise.agent.TokenLedger;
import com.nedkuj.pathwise.agent.health.ResilienceReport.Spend;
import com.nedkuj.pathwise.agent.health.ResilienceReport.TaskSpend;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** The resilience report's JSON shape, with the monitor mocked. */
@WebMvcTest(ResilienceController.class)
// The web UI's controller advice is part of every MVC slice and reads the failure-drill setting.
@EnableConfigurationProperties(AgentProperties.class)
class ResilienceControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private ResilienceMonitor monitor;

    @Test
    void reportsTheFallbackRateAndEachModelsBreaker() {
        given(monitor.report()).willReturn(new ResilienceReport(Instant.parse("2026-12-07T09:00:00Z"),
                new Tally(6, 1, 3), List.of(),
                List.of(new ModelPanel(new ModelHealth(AnswerSource.LLM, "claude-haiku-5-5", CircuitState.HALF_OPEN, 3,
                        Duration.ZERO), 10, 6, 800, 1900)),
                List.of(), List.of(),
                new Spend(List.of(new TaskSpend("goal", 1_000, 200, new BigDecimal("0.0002"), true)),
                        new TaskSpend("all", 1_000, 200, new BigDecimal("0.0002"), true),
                        new TokenLedger.DailySpend(LocalDate.parse("2026-12-07"), 1_200, 10_000))));

        var json = assertThat(mvc.get().uri("/api/agent/resilience")).hasStatusOk().bodyJson();

        json.extractingPath("$.overall.total").isEqualTo(10);
        json.extractingPath("$.overall.rulesPercent").isEqualTo(30);
        json.extractingPath("$.models[0].health.model").isEqualTo("claude-haiku-5-5");
        json.extractingPath("$.models[0].health.circuit").isEqualTo("HALF_OPEN");
        json.extractingPath("$.models[0].successPercent").isEqualTo(60);
        json.extractingPath("$.spend.tasks[0].totalTokens").isEqualTo(1_200);
        json.extractingPath("$.spend.today.cap").isEqualTo(10_000);
    }
}
