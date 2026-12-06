package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.agent.CoachRateLimited;
import com.nedkuj.pathwise.agent.DrillsDisabledException;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.GoalInterpreter;
import com.nedkuj.pathwise.agent.health.ResilienceMonitor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The resilience panel: a live view of who answers the AI coach's questions, why the main model
 * missed, and each model's circuit breaker. The panel polls itself every two seconds; a test
 * question, with a failure drill in the demo profile, moves the numbers on camera.
 */
@Controller
class ResilienceUiController {

    /** A goal every tier can map, so a test question always lands somewhere visible. */
    static final String TEST_GOAL = "Java backend developer with Spring Boot and Docker";

    private final ResilienceMonitor monitor;
    private final GoalInterpreter interpreter;

    ResilienceUiController(ResilienceMonitor monitor, GoalInterpreter interpreter) {
        this.monitor = monitor;
        this.interpreter = interpreter;
    }

    @GetMapping("/agent")
    String page(Model model) {
        model.addAttribute("report", monitor.report());
        model.addAttribute("testGoal", TEST_GOAL);
        return "agent-health";
    }

    @GetMapping("/agent/panel")
    String panel(Model model) {
        model.addAttribute("report", monitor.report());
        return "agent-health :: panel";
    }

    /** Asks the coach to map {@link #TEST_GOAL}, then answers with the refreshed page and a toast saying who answered. */
    @CoachRateLimited
    @PostMapping("/agent/test-question")
    String testQuestion(@RequestParam(defaultValue = "NONE") FailureDrill drill, Model model) {
        try {
            var interpretation = interpreter.interpret(TEST_GOAL, drill);
            model.addAttribute("toast", switch (interpretation.source()) {
                case LLM -> Toast.success("Claude answered", "Mapped in %d ms by %s."
                        .formatted(interpretation.durationMillis(), interpretation.model()));
                case BACKUP_LLM, GEMINI -> Toast.success("The backup model answered", "The main model missed, so %s mapped it in %d ms."
                        .formatted(interpretation.model(), interpretation.durationMillis()));
                case FALLBACK -> Toast.info("The built-in rules answered", interpretation.fallbackReason().message());
            });
        } catch (DrillsDisabledException e) {
            model.addAttribute("toast", Toast.error("Drills are off", e.getMessage()));
        }
        return page(model);
    }
}
