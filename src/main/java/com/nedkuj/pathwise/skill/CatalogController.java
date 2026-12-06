package com.nedkuj.pathwise.skill;

import com.nedkuj.pathwise.goal.RoleCatalog;
import com.nedkuj.pathwise.goal.RoleTemplate;
import com.nedkuj.pathwise.web.ApiDocs;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Read-only views of the skill graph and the role templates. */
@RestController
@Tag(name = ApiDocs.SKILL_GRAPH)
@RequestMapping("/api")
class CatalogController {

    private final SkillGraph graph;
    private final RoleCatalog roles;

    CatalogController(SkillGraph graph, RoleCatalog roles) {
        this.graph = graph;
        this.roles = roles;
    }

    @Operation(summary = "List the skill graph", description = "All 100 skills with their category and prerequisites.")
    @GetMapping("/skills")
    List<Skill> skills() {
        return graph.all();
    }

    @Operation(summary = "Get a skill")
    @ApiResponse(responseCode = "200", description = "The skill", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No skill with this id")
    @GetMapping("/skills/{id}")
    ResponseEntity<Skill> skill(@PathVariable int id) {
        return ResponseEntity.of(graph.find(id));
    }

    @Operation(
            summary = "List the role templates",
            description = "The roles a goal can point at, such as java-backend, with the skills and levels "
                    + "each one asks for.")
    @GetMapping("/roles")
    List<RoleTemplate> roles() {
        return roles.all();
    }
}
