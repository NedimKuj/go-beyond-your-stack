package com.nedkuj.pathwise.agent.ask;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest(properties = "pathwise.agent.drills=true")
@AutoConfigureMockMvc
class CoachQuestionApiTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void answersFromTheFactsWhenClaudeIsRejected() {
        var profile = javaBackendProfile();

        var answer = assertThat(mvc.post().uri(profile + "/coach/questions?drill=BAD_KEY")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\": \"Why is Spring Boot on my path?\"}"))
                .hasStatusOk().bodyJson();

        answer.extractingPath("$.subject.skill.name").isEqualTo("Spring Boot");
        answer.extractingPath("$.subject.standing").isEqualTo("ON_PATH");
        answer.extractingPath("$.relevance").isEqualTo("NEEDED");
        answer.extractingPath("$.provenance.source").isEqualTo("FALLBACK");
        answer.extractingPath("$.provenance.fallbackReason").isEqualTo("REJECTED");
    }

    @Test
    void refusesABlankQuestion() {
        var profile = javaBackendProfile();

        assertThat(mvc.post().uri(profile + "/coach/questions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\": \" \"}"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    private String javaBackendProfile() {
        return mvc.post().uri("/api/profiles")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Ana", "yearsOfExperience": 4,
                         "skills": [{"skillId": 124, "level": "ADVANCED", "years": 4}],
                         "goal": {"type": "ROLE", "roleId": "java-backend"}, "hoursPerWeek": 10}
                        """)
                .exchange()
                .getResponse()
                .getHeader("Location");
    }
}
