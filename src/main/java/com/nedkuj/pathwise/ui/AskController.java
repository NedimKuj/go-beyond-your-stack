package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.agent.CoachRateLimited;
import com.nedkuj.pathwise.agent.DrillsDisabledException;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.ask.QuestionCoach;
import com.nedkuj.pathwise.agent.ask.QuestionRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The coach palette's questions. Each answer comes back as one exchange that htmx puts at the top of
 * the palette's thread, under the input, so the next question is always one keystroke away.
 */
@Controller
class AskController {

    private final QuestionCoach coach;

    AskController(QuestionCoach coach) {
        this.coach = coach;
    }

    @CoachRateLimited
    @PostMapping("/profiles/{id}/ask")
    String ask(
            @PathVariable UUID id,
            @Valid @ModelAttribute QuestionRequest request,
            BindingResult result,
            @RequestParam(defaultValue = "NONE") FailureDrill drill,
            Model model) {
        if (result.hasErrors()) {
            model.addAttribute("message", "Write a question of up to 300 characters.");
            return "fragments/ask :: refused(message=${message})";
        }
        try {
            model.addAttribute("answer", coach.ask(id, request.question(), drill));
            return "fragments/ask :: exchange(answer=${answer}, open=true)";
        } catch (DrillsDisabledException e) {
            model.addAttribute("message", e.getMessage());
            return "fragments/ask :: refused(message=${message})";
        }
    }
}
