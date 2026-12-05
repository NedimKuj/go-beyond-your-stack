package com.nedkuj.pathwise.path;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest
@AutoConfigureMockMvc
class LearningPathApiTest {

    @TestConfiguration
    static class FixedClock {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-07T09:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvcTester mvc;

    private String profile;

    @BeforeEach
    void createProfile() {
        // A Python developer who wants Spring Boot at intermediate level, 10 hours a week
        profile = mvc.post().uri("/api/profiles")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "name": "Kai",
                          "yearsOfExperience": 1,
                          "skills": [{"skillId": 75, "level": "ADVANCED", "years": 1}],
                          "goal": {"type": "STACK", "skillId": 80, "level": "INTERMEDIATE"},
                          "hoursPerWeek": 10
                        }
                        """)
                .exchange()
                .getResponse()
                .getHeader("Location");
    }

    @Test
    void pathListsPrerequisitesFirstWithTimeEstimates() {
        var path = assertThat(mvc.get().uri(profile + "/path")).hasStatusOk().bodyJson();

        path.extractingPath("$.steps[*].skill.name").asArray().containsExactly("Java", "Spring Boot");
        // Java to beginner: 20 h; Spring Boot to intermediate: 3 x 20 h
        path.extractingPath("$.totalHours").isEqualTo(80);
        path.extractingPath("$.weeksRemaining").isEqualTo(8);
        path.extractingPath("$.estimatedFinish").isEqualTo("2027-02-01");
    }

    @Test
    void completingAStepSaysWhatComesNextAndRaisesTheSkill() {
        var report = assertThat(mvc.post().uri(profile + "/path/steps/56/complete")).hasStatusOk().bodyJson();

        report.extractingPath("$.completedSteps").isEqualTo(1);
        report.extractingPath("$.nextStep.skill.name").isEqualTo("Spring Boot");
        report.extractingPath("$.remainingHours").isEqualTo(60);
        report.extractingPath("$.percentComplete").isEqualTo(25);
        report.extractingPath("$.summary").asString().startsWith("Java done").contains("Next: Spring Boot");

        assertThat(mvc.get().uri(profile)).bodyJson()
                .extractingPath("$.skills[?(@.skillId == 56)].level").asArray().containsExactly("BEGINNER");
    }

    @Test
    void stepsCannotBeDoneBeforeTheirPrerequisites() {
        assertThat(mvc.post().uri(profile + "/path/steps/80/complete"))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo("Finish Java before Spring Boot");
    }

    @Test
    void finishingEveryStepEndsThePath() {
        mvc.post().uri(profile + "/path/steps/56/complete").exchange();
        var report = assertThat(mvc.post().uri(profile + "/path/steps/80/complete")).hasStatusOk().bodyJson();

        report.extractingPath("$.finished").isEqualTo(true);
        report.extractingPath("$.percentComplete").isEqualTo(100);
        report.extractingPath("$.nextStep").isNull();
    }

    @Test
    void changingTheGoalReplansAndReportsTheDifference() {
        mvc.post().uri(profile + "/path/steps/56/complete").exchange();

        assertThat(mvc.put().uri(profile + "/goal/skills/14")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"level\": \"BEGINNER\"}"))
                .hasStatusOk();

        var path = assertThat(mvc.get().uri(profile + "/path")).hasStatusOk().bodyJson();
        path.extractingPath("$.steps[0].status").isEqualTo("DONE");
        path.extractingPath("$.lastChange.cause").isEqualTo("Added PostgreSQL to the goal");
        path.extractingPath("$.lastChange.added[*].name").asArray().containsExactlyInAnyOrder("PostgreSQL", "SQL");
        path.extractingPath("$.lastChange.remainingHoursBefore").isEqualTo(60);
        path.extractingPath("$.lastChange.remainingHoursAfter").isEqualTo(78);
    }

    @Test
    void kotlinGivesAHeadStartOnJavaThatThePathKeeps() {
        var kotlinDeveloper = mvc.post().uri("/api/profiles")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "name": "Kai",
                          "yearsOfExperience": 1,
                          "skills": [{"skillId": 124, "level": "ADVANCED", "years": 1}],
                          "goal": {"type": "STACK", "skillId": 56, "level": "INTERMEDIATE"},
                          "hoursPerWeek": 10
                        }
                        """)
                .exchange()
                .getResponse()
                .getHeader("Location");

        // Java to intermediate is 60 h; Kotlin counts as beginner and saves 40% of the 40 h left
        var gap = assertThat(mvc.get().uri(kotlinDeveloper + "/gaps")).hasStatusOk().bodyJson();
        gap.extractingPath("$.totalHours").isEqualTo(24);
        gap.extractingPath("$.hoursSaved").isEqualTo(36);
        gap.extractingPath("$.headStarts[0].from.name").isEqualTo("Kotlin");

        var path = assertThat(mvc.get().uri(kotlinDeveloper + "/path")).hasStatusOk().bodyJson();
        path.extractingPath("$.steps[0].estimatedHours").isEqualTo(24);
        path.extractingPath("$.steps[0].headStart.hoursSaved").isEqualTo(36);
    }

    @Test
    void eachStepAheadSaysWhereToLearnIt() {
        var resources = assertThat(mvc.get().uri(profile + "/path/resources")).hasStatusOk().bodyJson();

        resources.extractingPath("$[*].skill.name").asArray().containsExactly("Java", "Spring Boot");
        resources.extractingPath("$[0].resources[0].url").asString().startsWith("https://");

        mvc.post().uri(profile + "/path/steps/56/complete").exchange();
        assertThat(mvc.get().uri(profile + "/path/resources")).bodyJson()
                .extractingPath("$[*].skill.name").asArray().containsExactly("Spring Boot");
    }

    @Test
    void resourcesForASkillAndForAnUnknownOne() {
        assertThat(mvc.get().uri("/api/skills/80/resources")).hasStatusOk().bodyJson()
                .extractingPath("$.resources[0].kind").isEqualTo("DOCS");
        assertThat(mvc.get().uri("/api/skills/9999/resources")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void unknownStepIsNotFound() {
        assertThat(mvc.post().uri(profile + "/path/steps/19/complete")).hasStatus(HttpStatus.NOT_FOUND);
    }
}
