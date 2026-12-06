package com.nedkuj.pathwise.path;

import com.nedkuj.pathwise.web.ApiDocs;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = ApiDocs.LEARNING_PATH)
@RequestMapping("/api/profiles/{profileId}")
class LearningPathController {

    private final LearningPathService paths;

    LearningPathController(LearningPathService paths) {
        this.paths = paths;
    }

    @Operation(
            summary = "Get the learning path",
            description = "The gaps as ordered steps, prerequisites first, each with its hour estimate, "
                    + "plus the hours left and the finish date at the profile's weekly budget.")
    @ApiResponse(responseCode = "200", description = "The learning path", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @GetMapping("/path")
    LearningPath path(@PathVariable UUID profileId) {
        return paths.path(profileId);
    }

    /** Puts the remaining steps in a new order, for example one the AI coach proposed and the person accepted. */
    @Operation(
            summary = "Reorder the remaining steps",
            description = "Takes every remaining step's skill id once, first to learn first, for example an "
                    + "order the AI coach proposed.")
    @ApiResponse(responseCode = "200", description = "The path in its new order", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @ApiResponse(responseCode = "422", description = "The order leaves out a step or breaks a prerequisite")
    @PutMapping("/path/order")
    LearningPath reorder(@PathVariable UUID profileId, @Valid @RequestBody StepOrderRequest request) {
        return paths.reorder(profileId, request.skillIds());
    }

    @Operation(summary = "Get progress", description = "Share of hours done, the next step and the weeks left.")
    @ApiResponse(responseCode = "200", description = "The progress report", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @GetMapping("/progress")
    ProgressReport progress(@PathVariable UUID profileId) {
        return paths.progress(profileId);
    }

    @Operation(summary = "Mark a step done")
    @ApiResponse(responseCode = "200", description = "The new progress", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id, or the step is not on its path")
    @ApiResponse(responseCode = "409", description = "The step's prerequisites are not done yet")
    @PostMapping("/path/steps/{skillId}/complete")
    ProgressReport completeStep(@PathVariable UUID profileId, @PathVariable int skillId) {
        return paths.completeStep(profileId, skillId);
    }
}
