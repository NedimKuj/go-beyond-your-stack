package com.nedkuj.pathwise.agent.skips;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest(properties = "pathwise.agent.drills=true")
@AutoConfigureMockMvc
class SkipExplanationApiTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void showsTheKotlinHeadStartFactsOnJavaEvenWithoutClaude() {
        var profile = mvc.post().uri("/api/profiles")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Ana", "yearsOfExperience": 4,
                         "skills": [{"skillId": 124, "level": "ADVANCED", "years": 4}],
                         "goal": {"type": "STACK", "skillId": 56, "level": "ADVANCED"}, "hoursPerWeek": 10}
                        """)
                .exchange()
                .getResponse()
                .getHeader("Location");

        var explained = assertThat(mvc.get().uri(profile + "/head-starts/explained?drill=BAD_KEY"))
                .hasStatusOk().bodyJson();

        explained.extractingPath("$.explanations[0].headStart.skill.name").isEqualTo("Java");
        explained.extractingPath("$.explanations[0].headStart.from.name").isEqualTo("Kotlin");
        explained.extractingPath("$.explanations[0].headStart.focus").asArray().isNotEmpty();
        explained.extractingPath("$.explanations[0].coachNotes").isNull();
        explained.extractingPath("$.provenance.fallbackReason").isEqualTo("REJECTED");
    }
}
