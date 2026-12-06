package com.nedkuj.pathwise.agent.ask;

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
class QuestionController {

    private final QuestionCoach coach;

    QuestionController(QuestionCoach coach) {
        this.coach = coach;
    }

    /**
     * Answers a question about the profile's goal and path. With drills on, {@code ?drill=} simulates
     * an LLM failure.
     */
    @Operation(
            summary = "Ask the coach a question",
            description = "Answers a question such as 'What about Kafka?' from the profile's own path, gaps "
                    + "and head starts. Skills outside the catalog are named as such, never invented.")
    @ApiResponse(responseCode = "200", description = "The answer and who gave it", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @ApiResponse(responseCode = "400", description = "The body failed validation")
    @CoachRateLimited
    @PostMapping("/api/profiles/{profileId}/coach/questions")
    CoachAnswer ask(
            @PathVariable UUID profileId,
            @Valid @RequestBody QuestionRequest request,
            @Parameter(description = ApiDocs.DRILL) @RequestParam(defaultValue = "NONE") FailureDrill drill) {
        return coach.ask(profileId, request.question(), drill);
    }
}
