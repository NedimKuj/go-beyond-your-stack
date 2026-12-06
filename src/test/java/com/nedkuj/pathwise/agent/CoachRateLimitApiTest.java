package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest(properties = "pathwise.agent.requests-per-minute=2")
@AutoConfigureMockMvc
class CoachRateLimitApiTest {

    private static final String QUESTION = "{\"question\": \"Why is Spring Boot on my path?\"}";

    @Autowired
    private MockMvcTester mvc;

    @Test
    void answersTooManyQuestionsFromOneProfileWith429AndRetryAfter() {
        var profile = profile("Ana");
        ask(profile);
        ask(profile);

        var limited = assertThat(mvc.post().uri(profile + "/coach/questions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(QUESTION));

        limited.hasStatus(HttpStatus.TOO_MANY_REQUESTS)
                .hasHeader(HttpHeaders.RETRY_AFTER, "60");
        limited.bodyJson().extractingPath("$.title").isEqualTo("Too many questions");
        limited.bodyJson().extractingPath("$.retryAfterSeconds").isEqualTo(60);
    }

    @Test
    void anotherProfileCanStillAsk() {
        var busy = profile("Ben");
        ask(busy);
        ask(busy);

        assertThat(mvc.post().uri(profile("Cleo") + "/coach/questions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(QUESTION))
                .hasStatusOk();
    }

    @Test
    void theWebUiShowsAPageSayingWhenToAskAgain() {
        var profile = profile("Dino");
        var page = "/profiles/" + profile.substring(profile.lastIndexOf('/') + 1) + "/ask";
        ask(profile);
        ask(profile);

        assertThat(mvc.post().uri(page).param("question", "What about Kafka?"))
                .hasStatus(HttpStatus.TOO_MANY_REQUESTS)
                .hasHeader(HttpHeaders.RETRY_AFTER, "60")
                .bodyText().contains("One moment", "at most 2 questions a minute");
    }

    private void ask(String profile) {
        assertThat(mvc.post().uri(profile + "/coach/questions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(QUESTION))
                .hasStatusOk();
    }

    private String profile(String name) {
        return mvc.post().uri("/api/profiles")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "%s", "yearsOfExperience": 4,
                         "skills": [{"skillId": 124, "level": "ADVANCED", "years": 4}],
                         "goal": {"type": "ROLE", "roleId": "java-backend"}, "hoursPerWeek": 10}
                        """.formatted(name))
                .exchange()
                .getResponse()
                .getHeader("Location");
    }
}
