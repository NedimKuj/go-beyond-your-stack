package com.nedkuj.pathwise.agent;

import com.nedkuj.pathwise.profile.ProfileService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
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
    @PostMapping("/api/goals/interpret")
    GoalInterpretation interpret(
            @Valid @RequestBody GoalTextRequest request,
            @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return interpreter.interpret(request.text(), drill);
    }

    /** Maps a free-text goal and makes it the profile's goal; the learning path replans from it. */
    @PostMapping("/api/profiles/{id}/goal/from-text")
    GoalFromText applyToProfile(
            @PathVariable UUID id,
            @Valid @RequestBody GoalTextRequest request,
            @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        profiles.get(id);
        var interpretation = interpreter.interpret(request.text(), drill);
        var profile = profiles.changeGoal(id, interpretation.goal());
        return new GoalFromText(interpretation, profile);
    }
}
