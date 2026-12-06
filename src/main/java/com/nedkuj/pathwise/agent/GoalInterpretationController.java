package com.nedkuj.pathwise.agent;

import com.nedkuj.pathwise.profile.ProfileService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = ApiDocs.COACH)
class GoalInterpretationController {

    private final GoalInterpreter interpreter;
    private final ProfileService profiles;

    GoalInterpretationController(GoalInterpreter interpreter, ProfileService profiles) {
        this.interpreter = interpreter;
        this.profiles = profiles;
    }

    /**
     * Maps a free-text goal to skills without changing anything, so the person can review it first.
     * With drills on, {@code ?drill=TIMEOUT} (or another {@link FailureDrill}) simulates an LLM failure.
     */
    @Operation(
            summary = "Interpret a goal in plain words",
            description = "Maps text such as 'Backend developer at a fintech, coming from Kotlin' to "
                    + "catalog skills and levels without saving anything, so the result can be reviewed "
                    + "first.")
    @ApiResponse(
            responseCode = "200",
            description = "The skills and levels the text maps to, and who answered",
            useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "The body failed validation")
    @ApiResponse(responseCode = "422", description = "No catalog skill matched the text")
    @CoachRateLimited
    @PostMapping("/api/goals/interpret")
    GoalInterpretation interpret(
            @Valid @RequestBody GoalTextRequest request,
            @Parameter(description = ApiDocs.DRILL) @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return interpreter.interpret(request.text(), drill);
    }

    /** Maps a free-text goal and makes it the profile's goal; the learning path replans from it. */
    @Operation(
            summary = "Set a profile's goal from plain words",
            description = "Interprets the text like the call above and makes the result the profile's goal; "
                    + "the learning path replans from it.")
    @ApiResponse(
            responseCode = "200",
            description = "The interpretation and the updated profile",
            useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @ApiResponse(responseCode = "400", description = "The body failed validation")
    @ApiResponse(responseCode = "422", description = "No catalog skill matched the text")
    @CoachRateLimited
    @PostMapping("/api/profiles/{id}/goal/from-text")
    GoalFromText applyToProfile(
            @PathVariable UUID id,
            @Valid @RequestBody GoalTextRequest request,
            @Parameter(description = ApiDocs.DRILL) @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        profiles.get(id);
        var interpretation = interpreter.interpret(request.text(), drill);
        var profile = profiles.changeGoal(id, interpretation.goal());
        return new GoalFromText(interpretation, profile);
    }
}
