package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.agent.CoachRateLimited;
import com.nedkuj.pathwise.agent.DrillsDisabledException;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.GoalInterpreter;
import com.nedkuj.pathwise.agent.GoalNotUnderstoodException;
import com.nedkuj.pathwise.agent.GoalTextRequest;
import com.nedkuj.pathwise.profile.ProfileService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The "set the goal in your own words" card on the profile step: turns a goal written in plain words
 * into skills and makes it the profile's goal, then shows how the goal was read (LLM or keyword
 * fallback) next to the new goal. In the demo profile the card also offers failure drills, to show
 * the fallback on purpose.
 */
@Controller
class CoachController {

    private final GoalInterpreter interpreter;
    private final ProfileService profiles;

    CoachController(GoalInterpreter interpreter, ProfileService profiles) {
        this.interpreter = interpreter;
        this.profiles = profiles;
    }

    @CoachRateLimited
    @PostMapping("/profiles/{id}/coach")
    String interpret(
            @PathVariable UUID id,
            @Valid @ModelAttribute GoalTextRequest request,
            BindingResult result,
            @RequestParam(defaultValue = "NONE") FailureDrill drill,
            RedirectAttributes redirect) {
        profiles.get(id);
        if (result.hasErrors()) {
            redirect.addFlashAttribute("toast", Toast.error("Describe your goal", "Write up to 500 characters."));
            return "redirect:/profiles/" + id;
        }
        try {
            var interpretation = interpreter.interpret(request.text(), drill);
            profiles.changeGoal(id, interpretation.goal());
            redirect.addFlashAttribute("interpretation", interpretation);
            var toast = switch (interpretation.source()) {
                case LLM, BACKUP_LLM, GEMINI -> Toast.success("Goal mapped by the AI coach", interpretation.summary());
                case FALLBACK -> Toast.info("Goal mapped by keywords", interpretation.fallbackReason().message());
            };
            redirect.addFlashAttribute("toast", toast);
            return "redirect:/profiles/" + id;
        } catch (GoalNotUnderstoodException e) {
            redirect.addFlashAttribute("coachText", request.text());
            redirect.addFlashAttribute("toast", Toast.error("Goal not understood", e.getMessage()));
            return "redirect:/profiles/" + id;
        } catch (DrillsDisabledException e) {
            redirect.addFlashAttribute("coachText", request.text());
            redirect.addFlashAttribute("toast", Toast.error("Drills are off", e.getMessage()));
            return "redirect:/profiles/" + id;
        }
    }
}
