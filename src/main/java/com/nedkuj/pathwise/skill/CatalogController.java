package com.nedkuj.pathwise.skill;

import com.nedkuj.pathwise.goal.RoleCatalog;
import com.nedkuj.pathwise.goal.RoleTemplate;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Read-only views of the skill graph and the role templates. */
@RestController
@RequestMapping("/api")
class CatalogController {

    private final SkillGraph graph;
    private final RoleCatalog roles;

    CatalogController(SkillGraph graph, RoleCatalog roles) {
        this.graph = graph;
        this.roles = roles;
    }

    @GetMapping("/skills")
    List<Skill> skills() {
        return graph.all();
    }

    @GetMapping("/skills/{id}")
    ResponseEntity<Skill> skill(@PathVariable int id) {
        return ResponseEntity.of(graph.find(id));
    }

    @GetMapping("/roles")
    List<RoleTemplate> roles() {
        return roles.all();
    }
}
