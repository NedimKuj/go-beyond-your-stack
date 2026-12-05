package com.nedkuj.pathwise.profile;

import static com.nedkuj.pathwise.support.Profiles.profile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

import com.nedkuj.pathwise.agent.AgentProperties;
import com.nedkuj.pathwise.goal.RoleGoal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** The profile API's web layer alone: binding, validation and error mapping, with the service mocked. */
@WebMvcTest(ProfileController.class)
// The web UI's controller advice is part of every MVC slice and reads the failure-drill setting.
@EnableConfigurationProperties(AgentProperties.class)
class ProfileControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private ProfileService profiles;

    @Test
    void createAnswers201WithTheNewProfilesLocation() {
        var created = profile(new RoleGoal("java-backend"));
        given(profiles.create(any())).willReturn(created);

        assertThat(mvc.post().uri("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Ada", "yearsOfExperience": 3, "skills": [],
                                 "goal": {"type": "ROLE", "roleId": "java-backend"}}
                                """))
                .hasStatus(HttpStatus.CREATED)
                .headers()
                .hasValue("Location", "http://localhost/api/profiles/" + created.id());
    }

    @Test
    void invalidBodyIsRejectedBeforeTheServiceIsCalled() {
        assertThat(mvc.post().uri("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": " ", "yearsOfExperience": 3, "skills": [],
                                 "goal": {"type": "ROLE", "roleId": "java-backend"}, "hoursPerWeek": 0}
                                """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);

        verifyNoInteractions(profiles);
    }

    @Test
    void unknownProfileIsANotFoundProblem() {
        var id = UUID.randomUUID();
        given(profiles.get(id)).willThrow(new ProfileNotFoundException(id));

        assertThat(mvc.get().uri("/api/profiles/{id}", id))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.title")
                .isEqualTo("Not found");
    }
}
