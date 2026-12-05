package com.nedkuj.pathwise.agent.order;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Arguing about the order over the API: the LLM is off in tests, so the prerequisite rules answer. */
@SpringBootTest(properties = "pathwise.agent.drills=true")
@AutoConfigureMockMvc
class StepOrderApiTest {

    @Autowired
    private MockMvcTester mvc;

    private String profile;

    @BeforeEach
    void createProfile() {
        // A Java backend goal from scratch: Docker (which needs Linux) comes late in the default order.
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
    void proposesAnOrderWithoutChangingThePath() {
        var proposal = assertThat(discuss("I want Docker before Spring Boot", "NONE")).hasStatusOk().bodyJson();

        proposal.extractingPath("$.provenance.source").isEqualTo("FALLBACK");
        proposal.extractingPath("$.provenance.fallbackReason").isEqualTo("SWITCHED_OFF");
        proposal.extractingPath("$.changed").isEqualTo(true);
        proposal.extractingPath("$.proposedOrder[*].name").asArray().startsWith("Java", "Linux", "Docker", "Spring Boot");
        assertThat(mvc.get().uri(profile + "/path")).bodyJson()
                .extractingPath("$.steps[1].skill.name").isEqualTo("Spring Boot");
    }

    @Test
    void aDrilledFailureStillAnswersAndSaysWhy() {
        var proposal = assertThat(discuss("Docker first", "OVERLOADED")).hasStatusOk().bodyJson();

        proposal.extractingPath("$.provenance.fallbackReason").isEqualTo("PROVIDER_ERROR");
        proposal.extractingPath("$.provenance.notices[0]").asString().contains("529");
        proposal.extractingPath("$.proposedOrder[0].name").isEqualTo("Linux");
    }

    @Test
    void anAcceptedOrderIsKeptThroughALaterReplan() {
        assertThat(reorder("[204, 13, 56, 80, 92, 14, 233, 221, 377, 1203, 71]")).hasStatusOk();

        mvc.put().uri(profile)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Ana", "yearsOfExperience": 2, "skills": [],
                         "goal": {"type": "ROLE", "roleId": "java-backend"}, "hoursPerWeek": 12}
                        """)
                .exchange();

        assertThat(mvc.get().uri(profile + "/path")).bodyJson()
                .extractingPath("$.steps[*].skill.name").asArray().startsWith("Linux", "Docker", "Java");
    }

    @Test
    void refusesAnOrderThatBreaksAPrerequisite() {
        assertThat(reorder("[13, 204, 56, 80, 92, 14, 233, 221, 377, 1203, 71]"))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .bodyJson()
                .extractingPath("$.problems[0]").isEqualTo("Docker comes before Linux, which it needs");
    }

    private MvcTestResult discuss(String message, String drill) {
        return mvc.post().uri(profile + "/path/order/discuss?drill=" + drill)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\": \"%s\"}".formatted(message))
                .exchange();
    }

    private MvcTestResult reorder(String skillIds) {
        return mvc.put().uri(profile + "/path/order")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"skillIds\": %s}".formatted(skillIds))
                .exchange();
    }
}
