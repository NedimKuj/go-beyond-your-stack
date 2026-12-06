package com.nedkuj.pathwise.agent.health;

import com.nedkuj.pathwise.web.ApiDocs;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = ApiDocs.COACH_HEALTH)
class ResilienceController {

    private final ResilienceMonitor monitor;

    ResilienceController(ResilienceMonitor monitor) {
        this.monitor = monitor;
    }

    /** Who answered, why the main model missed, each model's breaker and latency, and the latest answers. */
    @Operation(
            summary = "Read the AI coach health report",
            description = "Who answered since the app started, why the main tier missed, each tier's "
                    + "circuit breaker, calls and latency, and the latest answers. The AI coach health "
                    + "page shows the same data live.")
    @GetMapping("/api/agent/resilience")
    ResilienceReport resilience() {
        return monitor.report();
    }
}
