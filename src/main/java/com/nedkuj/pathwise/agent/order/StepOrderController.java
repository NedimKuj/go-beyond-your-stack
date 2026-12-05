package com.nedkuj.pathwise.agent.order;

import com.nedkuj.pathwise.agent.FailureDrill;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class StepOrderController {

    private final StepOrderCoach coach;

    StepOrderController(StepOrderCoach coach) {
        this.coach = coach;
    }

    /**
     * Answers a push-back on the step order with a proposal; nothing changes until it is accepted
     * with {@code PUT /api/profiles/{id}/path/order}. With drills on, {@code ?drill=} simulates an LLM failure.
     */
    @PostMapping("/api/profiles/{profileId}/path/order/discuss")
    OrderProposal discuss(
            @PathVariable UUID profileId,
            @Valid @RequestBody OrderRequest request,
            @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return coach.discuss(profileId, request.message(), drill);
    }
}
