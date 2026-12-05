package com.nedkuj.pathwise.agent.health;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ResilienceController {

    private final ResilienceMonitor monitor;

    ResilienceController(ResilienceMonitor monitor) {
        this.monitor = monitor;
    }

    /** Who answered, why the main model missed, each model's breaker and latency, and the latest answers. */
    @GetMapping("/api/agent/resilience")
    ResilienceReport resilience() {
        return monitor.report();
    }
}
