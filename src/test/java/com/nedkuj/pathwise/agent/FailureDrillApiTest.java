package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Drills on, as in the demo profile: each simulated failure ends in the fallback and says why. */
@SpringBootTest(properties = "pathwise.agent.drills=true")
@AutoConfigureMockMvc
class FailureDrillApiTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void aDrilledFailureFallsBackAndExplainsWhy() {
        var result = mvc.post().uri("/api/goals/interpret?drill=BAD_KEY")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\": \"Backend developer at a fintech, coming from Kotlin\"}")
                .exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.source").isEqualTo("FALLBACK");
        assertThat(result).bodyJson().extractingPath("$.fallbackReason").isEqualTo("REJECTED");
        assertThat(result).bodyJson().extractingPath("$.notices[0]").asString().contains("401");
    }

    @Test
    void theCoachCardOffersTheDrills() {
        var location = mvc.post().uri("/profiles/sample").exchange().getResponse().getRedirectedUrl();

        assertThat(mvc.get().uri(location))
                .hasStatusOk()
                .bodyText()
                .contains("Failure drill (demo)", "value=\"MALFORMED_ANSWER\"");
    }
}
