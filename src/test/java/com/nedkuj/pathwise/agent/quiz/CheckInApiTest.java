package com.nedkuj.pathwise.agent.quiz;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.json.JsonMapper;

/** The check-in over the API: the LLM is off in tests, so the lesson plan's questions and key-word grading answer. */
@SpringBootTest
@AutoConfigureMockMvc
class CheckInApiTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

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
    void goodAnswersPassAndMarkTheStepDone() {
        var quiz = start(56);
        // Answers that restate each question cover the lesson's key words.
        var answers = quiz.questions().stream().map(question -> question + " I used it in my exercise.").toList();

        var result = assertThat(answer(quiz, answers)).hasStatusOk().bodyJson();

        result.extractingPath("$.passed").isEqualTo(true);
        result.extractingPath("$.provenance.fallbackReason").isEqualTo("SWITCHED_OFF");
        result.extractingPath("$.progress.completedSteps").isEqualTo(1);
        result.extractingPath("$.answers[0].verdict").isEqualTo("CORRECT");
    }

    @Test
    void blankAnswersKeepTheStepOpen() {
        var quiz = start(56);

        var result = assertThat(answer(quiz, List.of("", "", ""))).hasStatusOk().bodyJson();

        result.extractingPath("$.passed").isEqualTo(false);
        result.extractingPath("$.score").isEqualTo(0.0);
        assertThat(mvc.get().uri(profile + "/progress")).bodyJson().extractingPath("$.completedSteps").isEqualTo(0);
    }

    @Test
    void aCheckInCanBeAnsweredOnlyOnce() {
        var quiz = start(56);
        answer(quiz, List.of("", "", ""));

        assertThat(answer(quiz, List.of("", "", ""))).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aStepWithOpenPrerequisitesCannotBeCheckedIn() {
        assertThat(mvc.post().uri(profile + "/path/steps/80/quiz")).hasStatus(HttpStatus.CONFLICT);
    }

    private Quiz start(int skillId) {
        var response = mvc.post().uri(profile + "/path/steps/%d/quiz".formatted(skillId)).exchange();
        assertThat(response).hasStatusOk().bodyJson().extractingPath("$.questions").asArray().hasSize(3);
        return JSON.readValue(response.getResponse().getContentAsByteArray(), Quiz.class);
    }

    private MvcTestResult answer(Quiz quiz, List<String> answers) {
        var body = answers.stream().map(JSON::writeValueAsString).collect(Collectors.joining(", ", "{\"answers\": [", "]}"));
        return mvc.post().uri(profile + "/quizzes/" + quiz.quizId() + "/answers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();
    }
}
