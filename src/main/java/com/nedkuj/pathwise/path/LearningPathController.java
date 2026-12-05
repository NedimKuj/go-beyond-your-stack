package com.nedkuj.pathwise.path;

import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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

    @GetMapping("/progress")
    ProgressReport progress(@PathVariable UUID profileId) {
        return paths.progress(profileId);
    }

    @PostMapping("/path/steps/{skillId}/complete")
    ProgressReport completeStep(@PathVariable UUID profileId, @PathVariable int skillId) {
        return paths.completeStep(profileId, skillId);
    }
}
