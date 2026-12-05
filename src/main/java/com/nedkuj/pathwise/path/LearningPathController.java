package com.nedkuj.pathwise.path;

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
@RequestMapping("/api/profiles/{profileId}")
class LearningPathController {

    private final LearningPathService paths;

    LearningPathController(LearningPathService paths) {
        this.paths = paths;
    }

    @GetMapping("/path")
    LearningPath path(@PathVariable UUID profileId) {
        return paths.path(profileId);
    }

    /** Puts the remaining steps in a new order, for example one the AI coach proposed and the person accepted. */
    @PutMapping("/path/order")
    LearningPath reorder(@PathVariable UUID profileId, @Valid @RequestBody StepOrderRequest request) {
        return paths.reorder(profileId, request.skillIds());
    }

    @GetMapping("/progress")
    ProgressReport progress(@PathVariable UUID profileId) {
        return paths.progress(profileId);
    }

    @PostMapping("/path/steps/{skillId}/complete")
    ProgressReport completeStep(@PathVariable UUID profileId, @PathVariable int skillId) {
        return paths.completeStep(profileId, skillId);
    }
}
