package com.nedkuj.pathwise.path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.nedkuj.pathwise.agent.AgentProperties;
import com.nedkuj.pathwise.skill.SkillRef;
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

/** The path API's web layer alone: how a refused step reaches the client, with the service mocked. */
@WebMvcTest(LearningPathController.class)
// The web UI's controller advice is part of every MVC slice and reads the failure-drill setting.
@EnableConfigurationProperties(AgentProperties.class)
class LearningPathControllerTest {

    private static final UUID PROFILE = UUID.randomUUID();
    private static final int SPRING_BOOT = 80;

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private LearningPathService paths;

    @Test
    void stepWithOpenPrerequisitesIsAConflict() {
        given(paths.completeStep(PROFILE, SPRING_BOOT)).willThrow(new PrerequisitesNotDoneException(
                new SkillRef(SPRING_BOOT, "Spring Boot"), List.of(new Prerequisite(56, "Java"))));

        assertThat(mvc.post().uri("/api/profiles/{id}/path/steps/{skillId}/complete", PROFILE, SPRING_BOOT))
                .hasStatus(HttpStatus.CONFLICT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo("Finish Java before Spring Boot");
    }

    @Test
    void stepNotOnThePathIsNotFound() {
        given(paths.completeStep(PROFILE, 999)).willThrow(new StepNotFoundException(999));

        assertThat(mvc.post().uri("/api/profiles/{id}/path/steps/{skillId}/complete", PROFILE, 999))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void reorderWithoutStepsIsRejectedBeforeTheServiceIsCalled() {
        assertThat(mvc.put().uri("/api/profiles/{id}/path/order", PROFILE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillIds\": []}"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }
}
