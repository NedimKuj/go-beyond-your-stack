package com.nedkuj.pathwise.agent.order;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = ApiDocs.COACH)
class StepOrderController {

    private final StepOrderCoach coach;

    StepOrderController(StepOrderCoach coach) {
        this.coach = coach;
    }

    /**
     * Answers a push-back on the step order with a proposal; nothing changes until it is accepted
     * with {@code PUT /api/profiles/{id}/path/order}. With drills on, {@code ?drill=} simulates an LLM failure.
     */
    @Operation(
            summary = "Push back on the step order",
            description = "Answers a message such as 'I want Docker before Spring' with a proposed order "
                    + "that still respects prerequisites. Nothing changes until it is accepted with PUT "
                    + "/api/profiles/{profileId}/path/order.")
    @ApiResponse(responseCode = "200", description = "The proposed order and why", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @ApiResponse(responseCode = "400", description = "The body failed validation")
    @CoachRateLimited
    @PostMapping("/api/profiles/{profileId}/path/order/discuss")
    OrderProposal discuss(
            @PathVariable UUID profileId,
            @Valid @RequestBody OrderRequest request,
            @Parameter(description = ApiDocs.DRILL) @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return coach.discuss(profileId, request.message(), drill);
    }
}
