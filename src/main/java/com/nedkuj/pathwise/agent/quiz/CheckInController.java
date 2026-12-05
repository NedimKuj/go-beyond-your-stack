package com.nedkuj.pathwise.agent.quiz;

import com.nedkuj.pathwise.agent.FailureDrill;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profiles/{profileId}")
class CheckInController {

    private final CheckInCoach coach;

    CheckInController(CheckInCoach coach) {
        this.coach = coach;
    }

    /** Starts a check-in on a step that is ready to be marked done. */
    @PostMapping("/path/steps/{skillId}/quiz")
    Quiz start(
            @PathVariable UUID profileId,
            @PathVariable int skillId,
            @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return coach.start(profileId, skillId, drill);
    }

    /** Grades a check-in; a pass marks the step done and the result carries the new progress. */
    @PostMapping("/quizzes/{quizId}/answers")
    QuizResult answer(
            @PathVariable UUID profileId,
            @PathVariable UUID quizId,
            @Valid @RequestBody QuizAnswers request,
            @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return coach.answer(profileId, quizId, request.answers(), drill);
    }
}
