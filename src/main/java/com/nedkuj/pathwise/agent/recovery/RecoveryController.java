package com.nedkuj.pathwise.agent.recovery;

import com.nedkuj.pathwise.agent.CoachRateLimited;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.path.LearningPath;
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
@RequestMapping("/api/profiles/{profileId}/recovery")
class RecoveryController {

    private final RecoveryCoach coach;

    RecoveryController(RecoveryCoach coach) {
        this.coach = coach;
    }

    /** Proposes a tighter plan after missed weeks; nothing changes until it is applied. */
    @Operation(
            summary = "Propose a recovery plan",
            description = "After missed weeks, proposes goal skills to drop or aim lower on to win back the "
                    + "lost hours. Nothing changes until it is applied.")
    @ApiResponse(
            responseCode = "200",
            description = "The proposal, with the body that applies it",
            useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @ApiResponse(responseCode = "400", description = "The body failed validation")
    @CoachRateLimited
    @PostMapping
    RecoveryProposal propose(
            @PathVariable UUID profileId,
            @Valid @RequestBody RecoveryRequest request,
            @Parameter(description = ApiDocs.DRILL) @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return coach.propose(profileId, request, drill);
    }

    /** Applies an accepted plan, for example a proposal's {@code toApply()}; the path replans once. */
    @Operation(
            summary = "Apply a recovery plan",
            description = "Applies an accepted plan, for example a proposal's toApply; the path replans "
                    + "once.")
    @ApiResponse(responseCode = "200", description = "The replanned path", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @ApiResponse(responseCode = "400", description = "The body failed validation")
    @ApiResponse(responseCode = "422", description = "The plan drops or lowers a skill the goal does not have")
    @PostMapping("/apply")
    LearningPath apply(@PathVariable UUID profileId, @Valid @RequestBody RecoveryApply plan) {
        return coach.apply(profileId, plan);
    }
}
