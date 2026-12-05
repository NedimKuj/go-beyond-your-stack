package com.nedkuj.pathwise.agent.recovery;

import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.path.LearningPath;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profiles/{profileId}/recovery")
class RecoveryController {

    private final RecoveryCoach coach;

    RecoveryController(RecoveryCoach coach) {
        this.coach = coach;
    }

    /** Proposes a tighter plan after missed weeks; nothing changes until it is applied. */
    @PostMapping
    RecoveryProposal propose(
            @PathVariable UUID profileId,
            @Valid @RequestBody RecoveryRequest request,
            @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return coach.propose(profileId, request, drill);
    }

    /** Applies an accepted plan, for example a proposal's {@code toApply()}; the path replans once. */
    @PostMapping("/apply")
    LearningPath apply(@PathVariable UUID profileId, @Valid @RequestBody RecoveryApply plan) {
        return coach.apply(profileId, plan);
    }
}
