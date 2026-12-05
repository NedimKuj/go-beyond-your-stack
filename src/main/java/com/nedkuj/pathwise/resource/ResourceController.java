package com.nedkuj.pathwise.resource;

import com.nedkuj.pathwise.path.LearningPathService;
import com.nedkuj.pathwise.path.PathStep;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Where to learn a skill, and where to learn each step still ahead on a path. */
@RestController
class ResourceController {

    private final ResourceCatalog catalog;
    private final LearningPathService paths;

    ResourceController(ResourceCatalog catalog, LearningPathService paths) {
        this.catalog = catalog;
        this.paths = paths;
    }

    @GetMapping("/api/skills/{id}/resources")
    ResponseEntity<SkillResources> forSkill(@PathVariable int id) {
        return ResponseEntity.of(catalog.about(id));
    }

    @GetMapping("/api/profiles/{profileId}/path/resources")
    List<SkillResources> forPath(@PathVariable UUID profileId) {
        return paths.path(profileId).steps().stream()
                .filter(step -> !step.isDone())
                .map(PathStep::skill)
                .map(skill -> new SkillResources(skill, catalog.forSkill(skill.id())))
                .toList();
    }
}
