package com.nedkuj.pathwise.resource;

import com.nedkuj.pathwise.path.LearningPathService;
import com.nedkuj.pathwise.path.PathStep;
import com.nedkuj.pathwise.web.ApiDocs;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Where to learn a skill, and where to learn each step still ahead on a path. */
@RestController
@Tag(name = ApiDocs.RESOURCES)
class ResourceController {

    private final ResourceCatalog catalog;
    private final LearningPathService paths;

    ResourceController(ResourceCatalog catalog, LearningPathService paths) {
        this.catalog = catalog;
        this.paths = paths;
    }

    @Operation(summary = "Where to learn a skill")
    @ApiResponse(responseCode = "200", description = "The skill and where to learn it", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No skill with this id")
    @GetMapping("/api/skills/{id}/resources")
    ResponseEntity<SkillResources> forSkill(@PathVariable int id) {
        return ResponseEntity.of(catalog.about(id));
    }

    @Operation(
            summary = "Where to learn each step ahead",
            description = "Resources for every step on the path that is not done yet, in path order.")
    @ApiResponse(responseCode = "200", description = "Resources for each step still to do", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @GetMapping("/api/profiles/{profileId}/path/resources")
    List<SkillResources> forPath(@PathVariable UUID profileId) {
        return paths.path(profileId).steps().stream()
                .filter(step -> !step.isDone())
                .map(PathStep::skill)
                .map(skill -> new SkillResources(skill, catalog.forSkill(skill.id())))
                .toList();
    }
}
