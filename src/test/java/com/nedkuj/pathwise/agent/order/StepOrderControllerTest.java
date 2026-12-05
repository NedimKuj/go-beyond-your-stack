package com.nedkuj.pathwise.agent.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

import com.nedkuj.pathwise.agent.AgentProperties;
import com.nedkuj.pathwise.agent.AnswerSource;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.FallbackReason;
import com.nedkuj.pathwise.agent.Provenance;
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

/** The step-order API's web layer alone, with the coach mocked. */
@WebMvcTest(StepOrderController.class)
// The web UI's controller advice is part of every MVC slice and reads the failure-drill setting.
@EnableConfigurationProperties(AgentProperties.class)
class StepOrderControllerTest {

    private static final UUID PROFILE = UUID.fromString("00000000-0000-0000-0000-000000000007");
    private static final SkillRef LINUX = new SkillRef(204, "Linux");
    private static final SkillRef DOCKER = new SkillRef(13, "Docker");
    private static final SkillRef JAVA = new SkillRef(56, "Java");

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private StepOrderCoach coach;

    @Test
    void answersWithAProposalReadyToAccept() {
        given(coach.discuss(PROFILE, "Docker first", FailureDrill.OVERLOADED)).willReturn(new OrderProposal(
                "Docker first", "Linux comes first, since Docker needs it, then Docker.", true,
                List.of(JAVA, LINUX, DOCKER), List.of(LINUX, DOCKER, JAVA),
                new Provenance(AnswerSource.FALLBACK, null, FallbackReason.PROVIDER_ERROR,
                        List.of("Answered from the prerequisites alone instead."), 300)));

        var json = assertThat(mvc.post().uri("/api/profiles/{id}/path/order/discuss?drill=OVERLOADED", PROFILE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\": \"Docker first\"}"))
                .hasStatusOk()
                .bodyJson();

        json.extractingPath("$.changed").isEqualTo(true);
        json.extractingPath("$.proposedOrder[*].id").isEqualTo(List.of(204, 13, 56));
        json.extractingPath("$.provenance.source").isEqualTo("FALLBACK");
        json.extractingPath("$.provenance.fallbackReason").isEqualTo("PROVIDER_ERROR");
    }

    @Test
    void rejectsAnEmptyMessage() {
        assertThat(mvc.post().uri("/api/profiles/{id}/path/order/discuss", PROFILE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\": \"\"}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);

        verifyNoInteractions(coach);
    }

    @Test
    void rejectsAProfileIdThatIsNotAUuid() {
        assertThat(mvc.post().uri("/api/profiles/not-a-uuid/path/order/discuss")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\": \"Docker first\"}"))
                .hasStatus(HttpStatus.BAD_REQUEST);

        verifyNoInteractions(coach);
    }
}
