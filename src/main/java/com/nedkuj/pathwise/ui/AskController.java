package com.nedkuj.pathwise.ui;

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
 * The "Ask the coach" card in the sidebar of every journey step. A question is answered in place:
 * htmx swaps in the card with the answer, and the page around it stays as it is.
 */
@Controller
class AskController {

    private final QuestionCoach coach;
    private final JourneyHeader header;

    AskController(QuestionCoach coach, JourneyHeader header) {
        this.coach = coach;
        this.header = header;
    }

    @PostMapping("/profiles/{id}/ask")
    String ask(
            @PathVariable UUID id,
            @Valid @ModelAttribute QuestionRequest request,
            BindingResult result,
            @RequestParam(defaultValue = "PROFILE") JourneyStep step,
            @RequestParam(defaultValue = "NONE") FailureDrill drill,
            Model model) {
        header.addTo(id, model);
        model.addAttribute("step", step);
        if (result.hasErrors()) {
            model.addAttribute("askError", "Write a question of up to 300 characters.");
        } else {
            try {
                model.addAttribute("coachAnswer", coach.ask(id, request.question(), drill));
            } catch (DrillsDisabledException e) {
                model.addAttribute("askError", e.getMessage());
            }
        }
        return "fragments/ask :: card";
    }
}
