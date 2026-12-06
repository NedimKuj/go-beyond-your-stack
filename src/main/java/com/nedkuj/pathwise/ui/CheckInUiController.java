package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.agent.CoachRateLimited;
import com.nedkuj.pathwise.agent.DrillsDisabledException;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.quiz.CheckInCoach;
import com.nedkuj.pathwise.agent.quiz.QuizNotFoundException;
import com.nedkuj.pathwise.path.PrerequisitesNotDoneException;
import com.nedkuj.pathwise.path.StepNotFoundException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The check-in card on the path page: three questions before a step counts as done. */
@Controller
@RequestMapping("/profiles/{id}")
class CheckInUiController {

    private final CheckInCoach coach;

    CheckInUiController(CheckInCoach coach) {
        this.coach = coach;
    }

    @CoachRateLimited
    @PostMapping("/steps/{skillId}/quiz")
    String start(
            @PathVariable UUID id,
            @PathVariable int skillId,
            @RequestParam(defaultValue = "NONE") FailureDrill drill,
            RedirectAttributes redirect) {
        try {
            redirect.addFlashAttribute("quiz", coach.start(id, skillId, drill));
        } catch (PrerequisitesNotDoneException | StepNotFoundException e) {
            redirect.addFlashAttribute("toast", Toast.error("Not yet", e.getMessage()));
        } catch (DrillsDisabledException e) {
            redirect.addFlashAttribute("toast", Toast.error("Drills are off", e.getMessage()));
        }
        return redirectToPath(id);
    }

    @CoachRateLimited
    @PostMapping("/quizzes/{quizId}")
    String answer(
            @PathVariable UUID id,
            @PathVariable UUID quizId,
            @RequestParam(defaultValue = "") List<String> answers,
            @RequestParam(defaultValue = "NONE") FailureDrill drill,
            RedirectAttributes redirect) {
        try {
            var result = coach.answer(id, quizId, answers, drill);
            redirect.addFlashAttribute("quizResult", result);
            if (result.passed()) {
                redirect.addFlashAttribute("justDone", result.skill().id());
                redirect.addFlashAttribute("toast", Toast.success("Check-in passed", result.progress().summary()));
            } else {
                redirect.addFlashAttribute("toast", Toast.info("Not quite yet",
                        "%s stays open. Look over the feedback and try again.".formatted(result.skill().name())));
            }
        } catch (QuizNotFoundException e) {
            redirect.addFlashAttribute("toast", Toast.error("Check-in expired", e.getMessage()));
        } catch (DrillsDisabledException e) {
            redirect.addFlashAttribute("toast", Toast.error("Drills are off", e.getMessage()));
        }
        return redirectToPath(id);
    }

    private static String redirectToPath(UUID id) {
        return "redirect:/profiles/" + id + JourneyStep.PATH.pagePath();
    }
}
