package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;

import com.nedkuj.pathwise.goal.ProjectGoal;
import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.profile.ProfileNotFoundException;
import com.nedkuj.pathwise.profile.ProfileService;
import com.nedkuj.pathwise.skill.Level;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** The goal-interpretation API's web layer alone: binding, validation, drills and error mapping. */
@WebMvcTest(GoalInterpretationController.class)
// The web UI's controller advice is part of every MVC slice and reads the failure-drill setting.
@EnableConfigurationProperties(AgentProperties.class)
class GoalInterpretationControllerTest {

    private static final String GOAL = "Backend developer at a fintech, coming from Kotlin";

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private GoalInterpreter interpreter;

    @MockitoBean
    private ProfileService profiles;

    @Test
    void saysWhichTierAnsweredAndWhy() {
        given(interpreter.interpret(GOAL, FailureDrill.NONE)).willReturn(new GoalInterpretation(
                GOAL, AnswerSource.BACKUP_LLM, "claude-haiku-4-5", FallbackReason.TIMEOUT,
                "A Spring backend role.",
                List.of(new SuggestedSkill(56, "Java", Level.ADVANCED, "Main language")),
                new ProjectGoal(GOAL, List.of(new Requirement(56, Level.ADVANCED))),
                List.of("LLM attempt 1 of 2 failed: no answer within 15 seconds."), 16_200));

        var json = assertThat(mvc.post().uri("/api/goals/interpret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"%s\"}".formatted(GOAL)))
                .hasStatusOk()
                .bodyJson();

        json.extractingPath("$.source").isEqualTo("BACKUP_LLM");
        json.extractingPath("$.model").isEqualTo("claude-haiku-4-5");
        json.extractingPath("$.fallbackReason").isEqualTo("TIMEOUT");
        json.extractingPath("$.skills[0].name").isEqualTo("Java");
        json.extractingPath("$.notices[0]").asString().contains("no answer within 15 seconds");
    }

    @Test
    void passesTheDrillThrough() {
        given(interpreter.interpret(anyString(), any())).willThrow(new GoalNotUnderstoodException("x", List.of()));

        mvc.post().uri("/api/goals/interpret?drill=ALL_MODELS_OVERLOADED")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\": \"%s\"}".formatted(GOAL))
                .exchange();

        then(interpreter).should().interpret(GOAL, FailureDrill.ALL_MODELS_OVERLOADED);
    }

    @Test
    void rejectsABlankGoalBeforeAskingAnyModel() {
        assertThat(mvc.post().uri("/api/goals/interpret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"   \"}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);

        verifyNoInteractions(interpreter);
    }

    @Test
    void rejectsAGoalLongerThan500Characters() {
        assertThat(mvc.post().uri("/api/goals/interpret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"%s\"}".formatted("a".repeat(501))))
                .hasStatus(HttpStatus.BAD_REQUEST);

        verifyNoInteractions(interpreter);
    }

    @Test
    void anUnknownDrillIsABadRequest() {
        assertThat(mvc.post().uri("/api/goals/interpret?drill=METEOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"%s\"}".formatted(GOAL)))
                .hasStatus(HttpStatus.BAD_REQUEST);

        verifyNoInteractions(interpreter);
    }

    @Test
    void aDrillWhileDrillsAreOffIsABadRequestThatSaysHowToTurnThemOn() {
        given(interpreter.interpret(GOAL, FailureDrill.TIMEOUT)).willThrow(new DrillsDisabledException(FailureDrill.TIMEOUT));

        assertThat(mvc.post().uri("/api/goals/interpret?drill=TIMEOUT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"%s\"}".formatted(GOAL)))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.detail").asString().contains("pathwise.agent.drills=true");
    }

    @Test
    void aGoalNoTierUnderstandsIs422WithWhatWasTried() {
        given(interpreter.interpret("asdf", FailureDrill.NONE)).willThrow(
                new GoalNotUnderstoodException("asdf", List.of("No ANTHROPIC_API_KEY is set.", "Matched by keywords instead.")));

        var json = assertThat(mvc.post().uri("/api/goals/interpret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"asdf\"}"))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .bodyJson();

        json.extractingPath("$.title").isEqualTo("Goal not understood");
        json.extractingPath("$.notices[0]").isEqualTo("No ANTHROPIC_API_KEY is set.");
    }

    @Test
    void applyingToAMissingProfileIs404AndAsksNoModel() {
        var id = UUID.randomUUID();
        willThrow(new ProfileNotFoundException(id)).given(profiles).get(id);

        assertThat(mvc.post().uri("/api/profiles/{id}/goal/from-text", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"%s\"}".formatted(GOAL)))
                .hasStatus(HttpStatus.NOT_FOUND);

        then(interpreter).should(never()).interpret(anyString(), any());
    }
}
