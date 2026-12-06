package com.nedkuj.pathwise.agent.skips;

import com.nedkuj.pathwise.agent.CoachRateLimited;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.web.ApiDocs;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = ApiDocs.COACH)
class SkipExplanationController {

    private final SkipExplainer explainer;

    SkipExplanationController(SkipExplainer explainer) {
        this.explainer = explainer;
    }

    /** Each head start explained for this person. With drills on, {@code ?drill=} simulates an LLM failure. */
    @Operation(
            summary = "Explain what can be skipped",
            description = "Each head start the profile gets from skills it already has, with notes on what "
                    + "carries over and what to focus on instead.")
    @ApiResponse(responseCode = "200", description = "One explanation per head start", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @CoachRateLimited
    @GetMapping("/api/profiles/{profileId}/head-starts/explained")
    SkipExplanations explain(
            @PathVariable UUID profileId,
            @Parameter(description = ApiDocs.DRILL) @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return explainer.explain(profileId, drill);
    }
}
