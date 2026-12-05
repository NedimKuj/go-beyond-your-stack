package com.nedkuj.pathwise.agent.bite;

import com.nedkuj.pathwise.agent.FailureDrill;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class BiteController {

    private final BiteCoach coach;

    BiteController(BiteCoach coach) {
        this.coach = coach;
    }

    /**
     * Today's bite as a concrete plan with a checkable outcome; 204 once the path is finished. With
     * drills on, {@code ?drill=} simulates an LLM failure.
     */
    @GetMapping("/api/profiles/{profileId}/today/plan")
    ResponseEntity<BitePlan> plan(@PathVariable UUID profileId, @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return coach.plan(profileId, drill)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
