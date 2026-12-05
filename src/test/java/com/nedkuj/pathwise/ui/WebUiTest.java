package com.nedkuj.pathwise.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.agent.AnswerSource;
import com.nedkuj.pathwise.agent.order.OrderProposal;
import com.nedkuj.pathwise.agent.quiz.Quiz;
import com.nedkuj.pathwise.agent.recovery.RecoveryProposal;
import com.nedkuj.pathwise.path.LearningPathService;
import com.nedkuj.pathwise.path.PathStep;
import com.nedkuj.pathwise.skill.Level;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.api.AbstractStringAssert;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@SpringBootTest
@AutoConfigureMockMvc
class WebUiTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private LearningPathService paths;

    @Test
    void sampleProfileShowsUpOnTheHomePage() {
        createSample();

        assertThat(mvc.get().uri("/"))
                .hasStatusOk()
                .bodyText()
                .contains("Sam (sample)", "Java backend developer");
    }

    @Test
    void everyJourneyPageRendersWithTheAiCoachSlot() {
        var id = createSample();

        page(id, "").contains("Skills you have", "id=\"ai-coach\"", "Ask the coach", "id=\"goal-coach\"");
        page(id, "/gaps").contains("Skills to learn", "Spring Boot", "What you can skip and why", "id=\"ai-coach\"",
                "id=\"skip-card\"", "AI coach is reading");
        page(id, "/gaps/skips").contains("What you can skip and why", "Spend the time on", "Kotlin", "Built-in rules")
                .doesNotContain("AI coach is reading", "In your terms");
        page(id, "/path").contains("Your path", "Up next", "Where to learn", "id=\"ai-coach\"");
        page(id, "/progress").contains("Where you stand", "Mark done", "id=\"ai-coach\"");
        page(id, "/today").contains("before standup", "Start my mornings", "id=\"ai-coach\"");
        page(id, "/edit").contains("Save and replan", "Sam (sample)");
    }

    @Test
    void createsAProfileFromTheForm() {
        var result = mvc.post().uri("/profiles")
                .param("name", "Lea")
                .param("yearsOfExperience", "2")
                .param("hoursPerWeek", "6")
                .param("skillIds", "56")
                .param("skillLevels", "BEGINNER")
                .param("skillYears", "1")
                .param("goalKind", "STACK")
                .param("stackSkillId", "80")
                .param("stackLevel", "INTERMEDIATE")
                .exchange();

        assertThat(result).hasStatus(HttpStatus.FOUND);
        page(idFrom(result), "").contains("Lea", "Spring Boot at intermediate level");
    }

    @Test
    void showsValidationErrorsInTheForm() {
        assertThat(mvc.post().uri("/profiles")
                        .param("name", " ")
                        .param("yearsOfExperience", "2")
                        .param("hoursPerWeek", "6")
                        .param("goalKind", "ROLE"))
                .hasStatusOk()
                .bodyText()
                .contains("Finish describing your goal", "must not be blank");
    }

    @Test
    void markingTheNextStepDoneMovesProgressOn() {
        var id = createSample();
        PathStep next = paths.progress(id).nextStep();

        var result = mvc.post()
                .uri("/profiles/{id}/steps/{skill}/complete", id, next.skill().id())
                .param("returnTo", "PROGRESS")
                .exchange();

        assertThat(result).hasStatus(HttpStatus.FOUND).hasRedirectedUrl("/profiles/" + id + "/progress");
        assertThat(toast(result).tone()).isEqualTo(Toast.Tone.SUCCESS);
        assertThat(paths.progress(id).completedSteps()).isEqualTo(1);
    }

    @Test
    void stepWithOpenPrerequisitesIsRefusedWithANotice() {
        var id = createSample();
        var locked = paths.path(id).steps().stream()
                .filter(step -> !step.prerequisites().isEmpty())
                .findFirst()
                .orElseThrow();

        var result = mvc.post().uri("/profiles/{id}/steps/{skill}/complete", id, locked.skill().id()).exchange();

        assertThat(result).hasStatus(HttpStatus.FOUND);
        assertThat(toast(result).tone()).isEqualTo(Toast.Tone.ERROR);
        assertThat(paths.progress(id).completedSteps()).isZero();
    }

    @Test
    void addingAGoalSkillReportsTheReplan() {
        var id = createSample();

        var result = mvc.post().uri("/profiles/{id}/goal/skills", id)
                .param("skillId", "238")
                .param("level", "INTERMEDIATE")
                .exchange();

        assertThat(result).hasStatus(HttpStatus.FOUND).hasRedirectedUrl("/profiles/" + id + "/gaps");
        assertThat(toast(result).title()).contains("Added RabbitMQ to the goal");
        assertThat(toast(result).message()).contains("+1 step");
    }

    @Test
    void removingAGoalSkillCanBeUndoneFromTheToast() {
        var id = createSample();
        var skill = paths.path(id).steps().getFirst().skill();

        var removed = mvc.post().uri("/profiles/{id}/goal/skills/{skill}/remove", id, skill.id()).exchange();

        assertThat(removed).hasStatus(HttpStatus.FOUND).hasRedirectedUrl("/profiles/" + id + "/gaps");
        assertThat(toast(removed).title()).contains("Removed " + skill.name());
        var undo = toast(removed).undo();
        assertThat(undo.action()).isEqualTo("/profiles/%s/goal/skills/%d/restore".formatted(id, skill.id()));
        assertThat(undo.fields()).isEmpty();
        assertThat(paths.path(id).steps()).noneMatch(step -> step.skill().id() == skill.id());

        var restored = mvc.post().uri(undo.action()).exchange();

        assertThat(restored).hasStatus(HttpStatus.FOUND).hasRedirectedUrl("/profiles/" + id + "/gaps");
        assertThat(toast(restored).title()).contains("Restored " + skill.name());
        assertThat(toast(restored).undo()).isNull();
        assertThat(paths.path(id).steps()).anyMatch(step -> step.skill().id() == skill.id());
    }

    @Test
    void undoBringsAHandAddedSkillBackAtItsLevel() {
        var id = createSample();
        mvc.post().uri("/profiles/{id}/goal/skills", id)
                .param("skillId", "238")
                .param("level", "INTERMEDIATE")
                .exchange();

        var removed = mvc.post().uri("/profiles/{id}/goal/skills/238/remove", id).exchange();
        var undo = toast(removed).undo();
        assertThat(undo.fields()).containsExactly(Map.entry("level", "INTERMEDIATE"));

        var restore = mvc.post().uri(undo.action());
        undo.fields().forEach(restore::param);
        assertThat(restore.exchange()).hasStatus(HttpStatus.FOUND);

        assertThat(paths.path(id).steps())
                .filteredOn(step -> step.skill().id() == 238)
                .singleElement()
                .extracting(PathStep::targetLevel)
                .isEqualTo(Level.INTERMEDIATE);
    }

    @Test
    void gapCardsAskBeforeRemovingASkill() {
        var id = createSample();

        page(id, "/gaps").contains("hx-confirm=\"Remove ", "data-confirm-label=\"Remove\"", "You can undo it");
    }

    @Test
    void dailyModeShowsTodaysBiteAndLogsIt() {
        var id = createSample();

        var started = mvc.post().uri("/profiles/{id}/routine", id).param("minutesPerDay", "25").exchange();
        assertThat(started).hasStatus(HttpStatus.FOUND).hasRedirectedUrl("/profiles/" + id + "/today");
        assertThat(toast(started).title()).isEqualTo("25 minutes a day");
        page(id, "/today").contains("Today's bite", "Done for today", "Day one: 25 minutes", "The AI coach is planning your");
        page(id, "/today/plan").contains("Your plan for today", "Done when", "Built-in rules");

        var logged = mvc.post().uri("/profiles/{id}/today/done", id).exchange();
        assertThat(toast(logged).title()).isEqualTo("Bite logged");
        page(id, "/today").contains("bite is done", "Log a bonus bite");

        mvc.post().uri("/profiles/{id}/routine/stop", id).exchange();
        page(id, "/today").contains("Start my mornings");
    }

    @Test
    void aiCoachSetsTheGoalAndShowsHowItWasRead() {
        var id = createSample();

        var result = mvc.post().uri("/profiles/{id}/coach", id)
                .param("text", "I want to become a DevOps engineer")
                .exchange();

        assertThat(result).hasStatus(HttpStatus.FOUND).hasRedirectedUrl("/profiles/" + id);
        assertThat(toast(result).title()).isEqualTo("Goal mapped by keywords");
        assertThat(toast(result).message()).startsWith("The AI coach is switched off");
        assertThat(result.getMvcResult().getFlashMap().get("interpretation")).isNotNull();
        page(id, "").contains("Project goal").doesNotContain("Failure drill");
    }

    @Test
    void theCoachPaletteAnswersUnderTheInputAndKeepsTheConversation() {
        var id = createSample();
        page(id, "/path").contains("id=\"coach-palette\"", "data-coach-open", "What could I leave out?",
                "Answers show up here");

        assertThat(mvc.post().uri("/profiles/{id}/ask", id).param("question", "What about Kafka?"))
                .hasStatusOk()
                .bodyText()
                .startsWith("<li class=\"exchange\">")
                .contains("<details open", "What about Kafka?", "Kafka: not in the catalog", "Built-in rules")
                .doesNotContain("journey-main", "coach-palette");
        mvc.post().uri("/profiles/{id}/ask", id).param("question", "What's missing and why?").exchange();

        page(id, "/gaps").contains("2 earlier questions, kept in the coach.")
                .containsSubsequence("What&#39;s missing and why?", "What about Kafka?")
                .doesNotContain("Answers show up here");
        page(id, "/gaps").doesNotContain("id=\"goal-coach\"");
    }

    @Test
    void theCoachAsksForAQuestionWhenTheBoxIsEmpty() {
        var id = createSample();

        assertThat(mvc.post().uri("/profiles/{id}/ask", id).param("question", " "))
                .hasStatusOk()
                .bodyText()
                .contains("exchange--refused", "Write a question of up to 300 characters.");
    }

    @Test
    void aiCoachExplainsAGoalItCannotRead() {
        var id = createSample();

        var result = mvc.post().uri("/profiles/{id}/coach", id).param("text", "zzzz qqqq").exchange();

        assertThat(result).hasStatus(HttpStatus.FOUND).hasRedirectedUrl("/profiles/" + id);
        assertThat(toast(result).tone()).isEqualTo(Toast.Tone.ERROR);
        page(id, "").contains("Java backend developer");
    }

    @Test
    void orderCoachProposesAnOrderThatCanBeTakenAndUndone() {
        var id = createSample();
        var before = todoIds(id);
        page(id, "/path").contains("Argue about the order", "I want Docker before Spring");

        var asked = mvc.post().uri("/profiles/{id}/path/discuss", id)
                .param("message", "I want Docker before Spring")
                .exchange();

        assertThat(asked).hasStatus(HttpStatus.FOUND).hasRedirectedUrl("/profiles/" + id + "/path");
        var proposal = (OrderProposal) asked.getMvcResult().getFlashMap().get("orderProposal");
        assertThat(proposal.provenance().source()).isEqualTo(AnswerSource.FALLBACK);
        assertThat(proposal.reply()).startsWith("Done: Docker now comes before Spring Boot");
        assertThat(todoIds(id)).as("nothing changes until it is taken").isEqualTo(before);

        var taken = mvc.post().uri("/profiles/{id}/path/order", id)
                .param("skillIds", proposal.proposedSkillIds().stream().map(String::valueOf).toList().toArray(String[]::new))
                .exchange();

        assertThat(toast(taken).title()).isEqualTo("New order saved");
        assertThat(todoIds(id)).isEqualTo(proposal.proposedSkillIds());

        var undo = toast(taken).undo();
        var undone = mvc.post().uri(undo.action());
        undo.fields().forEach(undone::param);
        assertThat(undone.exchange()).hasStatus(HttpStatus.FOUND);
        assertThat(todoIds(id)).isEqualTo(before);
    }

    @Test
    void checkInAsksBeforeAStepIsMarkedDone() {
        var id = createSample();
        var next = paths.todo(id).getFirst().skill();
        page(id, "/path").contains("Check in");

        var started = mvc.post().uri("/profiles/{id}/steps/{skill}/quiz", id, next.id()).exchange();
        assertThat(started).hasStatus(HttpStatus.FOUND).hasRedirectedUrl("/profiles/" + id + "/path");
        var quiz = (Quiz) started.getMvcResult().getFlashMap().get("quiz");
        assertThat(quiz.questions()).hasSize(3);

        var answered = mvc.post().uri("/profiles/{id}/quizzes/{quiz}", id, quiz.quizId())
                .param("answers", "", "", "")
                .exchange();

        assertThat(toast(answered).title()).isEqualTo("Not quite yet");
        assertThat(paths.todo(id).getFirst().skill()).isEqualTo(next);
    }

    @Test
    void aMissedWeekPlanCanBeAcceptedAndUndone() {
        var id = createSample();
        var before = todoIds(id);
        page(id, "/progress").contains("Missed a week?", "Tighten my plan");

        var proposed = mvc.post().uri("/profiles/{id}/recovery", id).param("missedWeeks", "1").exchange();
        var proposal = (RecoveryProposal) proposed.getMvcResult().getFlashMap().get("recovery");
        assertThat(proposal.actions()).isNotEmpty();
        assertThat(todoIds(id)).isEqualTo(before);

        var apply = mvc.post().uri("/profiles/{id}/recovery/apply", id);
        proposal.toApply().drop().forEach(skillId -> apply.param("drop", String.valueOf(skillId)));
        proposal.toApply().lower().forEach(lowered -> apply.param("lower", lowered.skillId() + ":" + lowered.level()));
        var applied = apply.exchange();

        assertThat(toast(applied).title()).startsWith("Path replanned · Caught up by trimming");
        assertThat(paths.path(id).remainingHours()).isLessThan(proposal.hoursBefore());

        var undo = toast(applied).undo();
        var undone = mvc.post().uri(undo.action());
        undo.fields().forEach(undone::param);
        assertThat(undone.exchange()).hasStatus(HttpStatus.FOUND);
        assertThat(todoIds(id)).isEqualTo(before);
        assertThat(paths.path(id).remainingHours()).isEqualTo(proposal.hoursBefore());
    }

    @Test
    void aGarbledMissedWeekPlanIsRefusedWithAToast() {
        var id = createSample();
        var before = todoIds(id);

        var applied = mvc.post().uri("/profiles/{id}/recovery/apply", id).param("lower", "java:EXPERT").exchange();

        assertThat(applied).hasStatus(HttpStatus.FOUND);
        assertThat(toast(applied).title()).isEqualTo("Plan not applied");
        assertThat(todoIds(id)).isEqualTo(before);
    }

    @Test
    void unknownProfileRendersAnHtmlPage() {
        assertThat(mvc.get().uri("/profiles/{id}", UUID.randomUUID()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyText()
                .contains("Off the path");
    }

    private UUID createSample() {
        var result = mvc.post().uri("/profiles/sample").exchange();
        assertThat(result).hasStatus(HttpStatus.FOUND);
        return idFrom(result);
    }

    private List<Integer> todoIds(UUID id) {
        return paths.todo(id).stream().map(step -> step.skill().id()).toList();
    }

    private AbstractStringAssert<?> page(UUID id, String path) {
        return assertThat(mvc.get().uri("/profiles/" + id + path)).hasStatusOk().bodyText();
    }

    private static UUID idFrom(MvcTestResult result) {
        var location = result.getResponse().getRedirectedUrl();
        return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
    }

    private static Toast toast(MvcTestResult result) {
        return (Toast) result.getMvcResult().getFlashMap().get("toast");
    }
}
