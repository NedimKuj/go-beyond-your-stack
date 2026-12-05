package com.nedkuj.pathwise.profile;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest
@AutoConfigureMockMvc
class ProfileApiTest {

    private static final String JAVA_BACKEND_PROFILE = """
            {
              "name": "Ada",
              "yearsOfExperience": 6,
              "skills": [
                {"skillId": 124, "level": "ADVANCED", "years": 5},
                {"skillId": 233, "level": "ADVANCED", "years": 6}
              ],
              "goal": {"type": "ROLE", "roleId": "java-backend"},
              "hoursPerWeek": 10
            }
            """;

    @Autowired
    private MockMvcTester mvc;

    @Test
    void createsAndReadsBackAProfile() {
        var created = mvc.post().uri("/api/profiles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(JAVA_BACKEND_PROFILE)
                .exchange();

        assertThat(created).hasStatus(HttpStatus.CREATED).containsHeader("Location");
        assertThat(created).bodyJson().extractingPath("$.goal.type").isEqualTo("ROLE");
        assertThat(created).bodyJson().extractingPath("$.hoursPerWeek").isEqualTo(10);

        var location = created.getResponse().getHeader("Location");
        assertThat(mvc.get().uri(location))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.name")
                .isEqualTo("Ada");
    }

    @Test
    void rejectsInvalidInputAsProblemDetail() {
        assertThat(mvc.post().uri("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": " ", "yearsOfExperience": -1, "skills": [],
                                 "goal": {"type": "ROLE", "roleId": "java-backend"}}
                                """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void rejectsUnknownRoleAndSkill() {
        assertThat(mvc.post().uri("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JAVA_BACKEND_PROFILE.replace("java-backend", "astronaut")))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.detail")
                .asString()
                .contains("astronaut");

        assertThat(mvc.post().uri("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JAVA_BACKEND_PROFILE.replace("\"skillId\": 124", "\"skillId\": 99999")))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void missingProfileIsNotFound() {
        assertThat(mvc.get().uri("/api/profiles/00000000-0000-0000-0000-000000000000"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void addsAndRemovesGoalSkillsByHand() {
        var location = mvc.post().uri("/api/profiles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(JAVA_BACKEND_PROFILE)
                .exchange()
                .getResponse()
                .getHeader("Location");

        assertThat(mvc.put().uri(location + "/goal/skills/19")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"level\": \"BEGINNER\"}"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.adjustments.added[0].skillId")
                .isEqualTo(19);

        assertThat(mvc.delete().uri(location + "/goal/skills/71"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.adjustments.removed")
                .asArray()
                .containsExactly(71);

        assertThat(mvc.post().uri(location + "/goal/skills/71/restore"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.adjustments.removed")
                .asArray()
                .isEmpty();
    }

    @Test
    void listsSkillsAndRoles() {
        assertThat(mvc.get().uri("/api/skills")).hasStatusOk().bodyJson().extractingPath("$.length()").isEqualTo(100);
        assertThat(mvc.get().uri("/api/skills/80")).hasStatusOk().bodyJson()
                .extractingPath("$.prerequisiteIds[0]").isEqualTo(56);
        assertThat(mvc.get().uri("/api/skills/424242")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/roles")).hasStatusOk().bodyJson()
                .extractingPath("$[0].id").isEqualTo("java-backend");
    }
}
