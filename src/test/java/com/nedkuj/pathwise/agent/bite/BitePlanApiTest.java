package com.nedkuj.pathwise.agent.bite;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Today's bite plan over the API: the LLM is off in tests, so the lesson plan's task answers. */
@SpringBootTest(properties = "pathwise.agent.drills=true")
@AutoConfigureMockMvc
class BitePlanApiTest {

    @Autowired
    private MockMvcTester mvc;

    private String profile;

    @BeforeEach
    void createProfile() {
        profile = mvc.post().uri("/api/profiles")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Ana", "yearsOfExperience": 2, "skills": [],
                         "goal": {"type": "STACK", "skillId": 80, "level": "BEGINNER"}, "hoursPerWeek": 10}
                        """)
                .exchange()
                .getResponse()
                .getHeader("Location");
    }

    @Test
    void writesAPlanThatFitsTheSessionEvenWithoutClaude() {
        startRoutine(20);

        var plan = assertThat(mvc.get().uri(profile + "/today/plan")).hasStatusOk().bodyJson();

        plan.extractingPath("$.skill").isEqualTo("Java");
        plan.extractingPath("$.minutes").isEqualTo(20);
        plan.extractingPath("$.provenance.source").isEqualTo("FALLBACK");
        plan.extractingPath("$.provenance.fallbackReason").isEqualTo("SWITCHED_OFF");
        plan.extractingPath("$.steps[*].minutes").asArray().hasSize(3);
        plan.extractingPath("$.doneWhen").asString().startsWith("You have done the task above");
    }

    @Test
    void aDrilledFailureStillPlansAndSaysWhy() {
        startRoutine(15);

        var plan = assertThat(mvc.get().uri(profile + "/today/plan?drill=MALFORMED_ANSWER")).hasStatusOk().bodyJson();

        plan.extractingPath("$.provenance.fallbackReason").isEqualTo("INVALID_ANSWER");
        plan.extractingPath("$.provenance.notices[0]").asString().contains("not valid JSON");
    }

    @Test
    void needsTheDailyRoutine() {
        assertThat(mvc.get().uri(profile + "/today/plan")).hasStatus(HttpStatus.NOT_FOUND);
    }

    private void startRoutine(int minutes) {
        mvc.put().uri(profile + "/routine")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"minutesPerDay\": %d}".formatted(minutes))
                .exchange();
    }
}
