package com.nedkuj.pathwise.daily;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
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
class DailyRoutineApiTest {

    /** A clock the test can move forward a day at a time. Starts on Monday 7 December 2026. */
    static final class SteppingClock extends Clock {

        private Instant now = Instant.parse("2026-12-07T07:30:00Z");

        void advanceDays(int days) {
            now = now.plus(Duration.ofDays(days));
        }

        void reset() {
            now = Instant.parse("2026-12-07T07:30:00Z");
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @TestConfiguration
    static class Clocks {

        @Bean
        @Primary
        SteppingClock steppingClock() {
            return new SteppingClock();
        }
    }

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private SteppingClock clock;

    @BeforeEach
    void startOnMonday() {
        clock.reset();
    }

    @Test
    void startingTheRoutineCutsTheNextStepIntoBitesAndSetsTheWeeklyHours() {
        var profile = createProfile("{\"type\": \"STACK\", \"skillId\": 80, \"level\": \"INTERMEDIATE\"}");

        var bite = assertThat(startRoutine(profile, 30)).hasStatusOk().bodyJson();

        // Java to beginner is 20 h: 40 sessions of 30 minutes; the whole path is 80 h
        bite.extractingPath("$.step.skill.name").isEqualTo("Java");
        bite.extractingPath("$.session").isEqualTo(1);
        bite.extractingPath("$.sessionsInStep").isEqualTo(40);
        bite.extractingPath("$.sessionsLeft").isEqualTo(160);
        bite.extractingPath("$.message").asString().startsWith("Day one: 30 minutes on Java");
        bite.extractingPath("$.activity.title").isEqualTo("Your first steps in Java");
        bite.extractingPath("$.activity.url").isEqualTo("https://dev.java/learn/first-steps/");
        bite.extractingPath("$.activity.number").isEqualTo(1);
        bite.extractingPath("$.activity.task").asString().contains("javac");
        // 160 workdays from Monday 7 Dec 2026
        bite.extractingPath("$.finishOn").isEqualTo("2027-07-16");

        // 30 minutes on 5 workdays is 2.5 h, rounded to 3 h a week
        assertThat(mvc.get().uri(profile)).bodyJson().extractingPath("$.hoursPerWeek").isEqualTo(3);
        assertThat(mvc.get().uri(profile + "/path")).bodyJson()
                .extractingPath("$.lastChange.cause").isEqualTo("30 minutes a day before standup");
    }

    @Test
    void loggingASessionMovesTheStepAlongAndTheNextDayCarriesOn() {
        var profile = createProfile("{\"type\": \"STACK\", \"skillId\": 80, \"level\": \"INTERMEDIATE\"}");
        startRoutine(profile, 30).assertThat().hasStatusOk();

        var done = assertThat(mvc.post().uri(profile + "/today/done")).hasStatusOk().bodyJson();
        done.extractingPath("$.doneToday").isEqualTo(true);
        done.extractingPath("$.session").isEqualTo(2);
        done.extractingPath("$.message")
                .isEqualTo("Today's bite is done. Next time: Your first Java program.");

        clock.advanceDays(1);
        var tuesday = assertThat(mvc.get().uri(profile + "/today")).hasStatusOk().bodyJson();
        tuesday.extractingPath("$.doneToday").isEqualTo(false);
        tuesday.extractingPath("$.missedWorkdays").isEqualTo(0);
        tuesday.extractingPath("$.message").isEqualTo("Java: Your first Java program.");
        tuesday.extractingPath("$.activity.url").isEqualTo("https://dev.java/learn/first-steps/first-java-code/");
    }

    @Test
    void missedDaysNeedNoCatchUpAndOnlyMoveTheFinishDate() {
        var profile = createProfile("{\"type\": \"STACK\", \"skillId\": 80, \"level\": \"INTERMEDIATE\"}");
        startRoutine(profile, 30).assertThat().hasStatusOk();
        mvc.post().uri(profile + "/today/done").exchange();

        clock.advanceDays(3);
        var thursday = assertThat(mvc.get().uri(profile + "/today")).hasStatusOk().bodyJson();
        thursday.extractingPath("$.missedWorkdays").isEqualTo(2);
        thursday.extractingPath("$.session").isEqualTo(2);
        thursday.extractingPath("$.message").asString()
                .startsWith("Welcome back. No catch-up needed")
                .doesNotContain("behind", "streak");

        clock.advanceDays(7);
        assertThat(mvc.get().uri(profile + "/today")).bodyJson()
                .extractingPath("$.message").asString().contains("looking over where you stopped");
    }

    @Test
    void finishingAStepsMinutesMarksItDoneAndMovesOn() {
        // Prompt engineering to beginner is 4 h and Jira to beginner 2 h: two and one sessions of two
        // hours. Neither has a lesson plan, so their estimates set the number of sessions.
        var profile = createProfile("""
                {"type": "PROJECT", "description": "Team workflow",
                 "requirements": [{"skillId": 559, "level": "BEGINNER"}, {"skillId": 225, "level": "BEGINNER"}]}
                """);
        startRoutine(profile, 120).assertThat().hasStatusOk();

        mvc.post().uri(profile + "/today/done").exchange();
        clock.advanceDays(1);
        var stepDone = assertThat(mvc.post().uri(profile + "/today/done")).hasStatusOk().bodyJson();
        stepDone.extractingPath("$.message").isEqualTo("Prompt Engineering is done. Next up: Jira.");
        stepDone.extractingPath("$.step.skill.name").isEqualTo("Jira");
        assertThat(mvc.get().uri(profile + "/progress")).bodyJson().extractingPath("$.completedSteps").isEqualTo(1);

        clock.advanceDays(1);
        var finished = assertThat(mvc.post().uri(profile + "/today/done")).hasStatusOk().bodyJson();
        finished.extractingPath("$.finished").isEqualTo(true);
        finished.extractingPath("$.step").isNull();
    }

    @Test
    void longLessonsSplitIntoPartsAndTheLessonPlanCanOutlastTheEstimate() {
        // Git to beginner is 4 h, but its 12 chapters and a project need 29 sessions of 10 minutes
        var profile = createProfile("""
                {"type": "PROJECT", "description": "Version control",
                 "requirements": [{"skillId": 233, "level": "BEGINNER"}]}
                """);
        var bite = assertThat(startRoutine(profile, 10)).hasStatusOk().bodyJson();
        bite.extractingPath("$.sessionsInStep").isEqualTo(29);
        bite.extractingPath("$.activity.of").isEqualTo(13);

        for (int day = 0; day < 5; day++) {
            mvc.post().uri(profile + "/today/done").exchange();
            clock.advanceDays(1);
        }
        clock.advanceDays(2);
        // Lessons 1 to 3 took 2, 1 and 2 sessions; "Recording changes" is 30 minutes
        var monday = assertThat(mvc.get().uri(profile + "/today")).hasStatusOk().bodyJson();
        monday.extractingPath("$.activity.title").isEqualTo("Recording changes");
        monday.extractingPath("$.activity.number").isEqualTo(4);
        monday.extractingPath("$.activity.part").isEqualTo(1);
        monday.extractingPath("$.activity.parts").isEqualTo(3);
        monday.extractingPath("$.message").isEqualTo("Git: Recording changes (part 1 of 3).");
    }

    @Test
    void todayNeedsARoutineAndMinutesStayInRange() {
        var profile = createProfile("{\"type\": \"STACK\", \"skillId\": 56, \"level\": \"BEGINNER\"}");

        assertThat(mvc.get().uri(profile + "/today")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(startRoutine(profile, 2)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(startRoutine(profile, 500)).hasStatus(HttpStatus.BAD_REQUEST);

        startRoutine(profile, 20).assertThat().hasStatusOk();
        assertThat(mvc.delete().uri(profile + "/routine")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri(profile + "/today")).hasStatus(HttpStatus.NOT_FOUND);
    }

    private MockMvcTester.MockMvcRequestBuilder startRoutine(String profile, int minutes) {
        return mvc.put().uri(profile + "/routine")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"minutesPerDay\": %d}".formatted(minutes));
    }

    private String createProfile(String goal) {
        return mvc.post().uri("/api/profiles")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "name": "Ida",
                          "yearsOfExperience": 1,
                          "skills": [{"skillId": 75, "level": "ADVANCED", "years": 1}],
                          "goal": %s,
                          "hoursPerWeek": 5
                        }
                        """.formatted(goal))
                .exchange()
                .getResponse()
                .getHeader("Location");
    }
}
