package com.nedkuj.pathwise.agent.bite;

import com.nedkuj.pathwise.agent.CoachRateLimited;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.web.ApiDocs;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = ApiDocs.COACH)
class BiteController {

    private final BiteCoach coach;

    BiteController(BiteCoach coach) {
        this.coach = coach;
    }

    /**
     * Today's bite as a concrete plan with a checkable outcome; 204 once the path is finished. With
     * drills on, {@code ?drill=} simulates an LLM failure.
     */
    @Operation(
            summary = "Plan today's bite",
            description = "Turns today's bite into concrete steps that fit the session, with an outcome to "
                    + "check at the end.")
    @ApiResponse(responseCode = "200", description = "Today's plan and who wrote it", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "204", description = "The path is finished, nothing left to plan", content = @Content)
    @ApiResponse(responseCode = "404", description = "No profile with this id, or no daily routine yet")
    @CoachRateLimited
    @GetMapping("/api/profiles/{profileId}/today/plan")
    ResponseEntity<BitePlan> plan(
            @PathVariable UUID profileId,
            @Parameter(description = ApiDocs.DRILL) @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return coach.plan(profileId, drill)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
