package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Runs with the LLM switched off (see the test application.yml), so it covers the fallback end to end. */
@SpringBootTest
@AutoConfigureMockMvc
class GoalInterpretationApiTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void interpretsAFreeTextGoalWithTheFallback() {
        var result = post("/api/goals/interpret", "Backend developer at a fintech, coming from Kotlin");

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.source").isEqualTo("FALLBACK");
        assertThat(result).bodyJson().extractingPath("$.goal.type").isEqualTo("PROJECT");
        assertThat(result).bodyJson().extractingPath("$.skills[0].name").isEqualTo("Java");
        assertThat(result).bodyJson().extractingPath("$.fallbackReason").isEqualTo("SWITCHED_OFF");
        assertThat(result).bodyJson().extractingPath("$.notices[0]").asString().contains("switched off");
    }

    @Test
    void rejectsBlankAndOverlongText() {
        assertThat(post("/api/goals/interpret", " ")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/goals/interpret", "x".repeat(501))).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void refusesFailureDrillsWhenTheyAreOff() {
        var result = post("/api/goals/interpret?drill=TIMEOUT", "Backend developer");

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.detail").asString().contains("demo profile");
    }

    @Test
    void answers422WhenNoSkillIsFound() {
        var result = post("/api/goals/interpret", "become a better baker");

        assertThat(result).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.notices").asArray().isNotEmpty();
    }

    @Test
    void setsTheInterpretedGoalOnAProfileAndReplansThePath() {
        var created = mvc.post().uri("/api/profiles")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Ada", "yearsOfExperience": 3, "skills": [],
                         "goal": {"type": "STACK", "skillId": 92, "level": "BEGINNER"}}
                        """)
                .exchange();
        var location = created.getResponse().getHeader("Location");

        var applied = post(location + "/goal/from-text", "I want to build LLM agents with RAG");

        assertThat(applied).hasStatusOk();
        assertThat(applied).bodyJson().extractingPath("$.profile.goal.type").isEqualTo("PROJECT");
        assertThat(applied).bodyJson().extractingPath("$.interpretation.summary").asString()
                .startsWith("Matched the AI engineer template");
        assertThat(mvc.get().uri(location + "/path"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.steps[*].skill.name")
                .asArray()
                .contains("RAG");
    }

    private MvcTestResult post(String uri, String text) {
        return mvc.post().uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\": \"%s\"}".formatted(text))
                .exchange();
    }
}
