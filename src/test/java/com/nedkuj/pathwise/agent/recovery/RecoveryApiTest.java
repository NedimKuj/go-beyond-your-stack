package com.nedkuj.pathwise.agent.recovery;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Recovering a missed week over the API: the LLM is off in tests, so the trim-from-the-end rules answer. */
@SpringBootTest(properties = "pathwise.agent.drills=true")
@AutoConfigureMockMvc
class RecoveryApiTest {

    @Autowired
    private MockMvcTester mvc;

    private String profile;

    @BeforeEach
    void createProfile() {
        profile = mvc.post().uri("/api/profiles")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Ana", "yearsOfExperience": 2, "skills": [],
                         "goal": {"type": "ROLE", "roleId": "java-backend"}, "hoursPerWeek": 10}
                        """)
                .exchange()
                .getResponse()
                .getHeader("Location");
    }

    @Test
    void proposesATighterPlanWithoutChangingThePath() {
        var proposal = assertThat(mvc.post().uri(profile + "/recovery?drill=OVERLOADED")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"missedWeeks\": 2}"))
                .hasStatusOk().bodyJson();

        proposal.extractingPath("$.hoursToRecover").isEqualTo(20);
        proposal.extractingPath("$.provenance.fallbackReason").isEqualTo("PROVIDER_ERROR");
        proposal.extractingPath("$.actions[0].skill.name").isEqualTo("Microservices");
        proposal.extractingPath("$.weeksAfter").asNumber().satisfies(weeks -> assertThat(weeks.intValue()).isPositive());
        assertThat(mvc.get().uri(profile + "/path")).bodyJson()
                .extractingPath("$.steps[*].skill.name").asArray().contains("Microservices");
    }

    @Test
    void anAcceptedPlanReplansOnce() {
        assertThat(mvc.get().uri(profile + "/path")).bodyJson().extractingPath("$.steps[0].targetLevel").isEqualTo("ADVANCED");

        assertThat(mvc.post().uri(profile + "/recovery/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drop\": [71], \"lower\": [{\"skillId\": 56, \"level\": \"BEGINNER\"}]}"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.lastChange.cause").asString().startsWith("Caught up by trimming Microservices, Java");

        var path = assertThat(mvc.get().uri(profile + "/path")).bodyJson();
        path.extractingPath("$.steps[*].skill.name").asArray().doesNotContain("Microservices");
        // Spring Boot still needs Java at intermediate, so that is as low as Java can go.
        path.extractingPath("$.steps[0].targetLevel").isEqualTo("INTERMEDIATE");
    }

    @Test
    void refusesAPlanThatBreaksThePath() {
        assertThat(mvc.post().uri(profile + "/recovery/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drop\": [13], \"lower\": []}"))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .bodyJson()
                .extractingPath("$.problems[0]").isEqualTo("Docker can't be dropped: Microservices needs it");
    }
}
