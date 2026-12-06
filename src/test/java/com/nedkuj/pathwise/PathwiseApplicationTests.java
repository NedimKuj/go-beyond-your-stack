package com.nedkuj.pathwise;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest
@AutoConfigureMockMvc
class PathwiseApplicationTests {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void healthEndpointReportsUp() {
        assertThat(mvc.get().uri("/actuator/health"))
                .hasStatus(HttpStatus.OK)
                .bodyJson()
                .extractingPath("$.status")
                .isEqualTo("UP");
    }

    @Test
    void healthShowsTheAiCoachsBreakersAndTokens() {
        var health = assertThat(mvc.get().uri("/actuator/health")).hasStatus(HttpStatus.OK).bodyJson();

        health.extractingPath("$.components.aiCoach.status").isEqualTo("UP");
        health.extractingPath("$.components.aiCoach.details.models['claude-haiku-5-5'].circuit").isEqualTo("CLOSED");
        health.extractingPath("$.components.aiCoach.details.withinBudget").isEqualTo(true);
    }
}
