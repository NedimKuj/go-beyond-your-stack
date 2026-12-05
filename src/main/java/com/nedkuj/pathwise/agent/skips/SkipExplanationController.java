package com.nedkuj.pathwise.agent.skips;

import com.nedkuj.pathwise.agent.FailureDrill;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SkipExplanationController {

    private final SkipExplainer explainer;

    SkipExplanationController(SkipExplainer explainer) {
        this.explainer = explainer;
    }

    /** Each head start explained for this person. With drills on, {@code ?drill=} simulates an LLM failure. */
    @GetMapping("/api/profiles/{profileId}/head-starts/explained")
    SkipExplanations explain(@PathVariable UUID profileId, @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return explainer.explain(profileId, drill);
    }
}
