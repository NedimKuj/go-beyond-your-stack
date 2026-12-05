package com.nedkuj.pathwise.agent.ask;

import com.nedkuj.pathwise.agent.FailureDrill;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class QuestionController {

    private final QuestionCoach coach;

    QuestionController(QuestionCoach coach) {
        this.coach = coach;
    }

    /**
     * Answers a question about the profile's goal and path. With drills on, {@code ?drill=} simulates
     * an LLM failure.
     */
    @PostMapping("/api/profiles/{profileId}/coach/questions")
    CoachAnswer ask(
            @PathVariable UUID profileId,
            @Valid @RequestBody QuestionRequest request,
            @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return coach.ask(profileId, request.question(), drill);
    }
}
