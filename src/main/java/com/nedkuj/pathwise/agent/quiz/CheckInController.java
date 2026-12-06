package com.nedkuj.pathwise.agent.quiz;

import com.nedkuj.pathwise.agent.CoachRateLimited;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.web.ApiDocs;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = ApiDocs.COACH)
@RequestMapping("/api/profiles/{profileId}")
class CheckInController {

    private final CheckInCoach coach;

    CheckInController(CheckInCoach coach) {
        this.coach = coach;
    }

    /** Starts a check-in on a step that is ready to be marked done. */
    @Operation(
            summary = "Start a check-in on a step",
            description = "A short quiz on a step whose prerequisites are done. Passing it marks the step "
                    + "done.")
    @ApiResponse(responseCode = "200", description = "The check-in questions", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id, or the step is not on its path")
    @ApiResponse(responseCode = "409", description = "The step's prerequisites are not done yet")
    @CoachRateLimited
    @PostMapping("/path/steps/{skillId}/quiz")
    Quiz start(
            @PathVariable UUID profileId,
            @PathVariable int skillId,
            @Parameter(description = ApiDocs.DRILL) @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return coach.start(profileId, skillId, drill);
    }

    /** Grades a check-in; a pass marks the step done and the result carries the new progress. */
    @Operation(
            summary = "Answer a check-in",
            description = "Grades the answers in question order. A pass marks the step done and returns the "
                    + "new progress.")
    @ApiResponse(
            responseCode = "200",
            description = "A grade per answer and, on a pass, the new progress",
            useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No such profile or check-in")
    @ApiResponse(responseCode = "400", description = "The body failed validation")
    @CoachRateLimited
    @PostMapping("/quizzes/{quizId}/answers")
    QuizResult answer(
            @PathVariable UUID profileId,
            @PathVariable UUID quizId,
            @Valid @RequestBody QuizAnswers request,
            @Parameter(description = ApiDocs.DRILL) @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return coach.answer(profileId, quizId, request.answers(), drill);
    }
}
