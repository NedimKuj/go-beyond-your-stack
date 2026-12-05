package com.nedkuj.pathwise.goal;

import com.nedkuj.pathwise.skill.SkillGraph;
import com.nedkuj.pathwise.skill.UnknownSkillException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The role templates, checked against the skill graph when loaded. */
public final class RoleCatalog {

    private final Map<String, RoleTemplate> roles = new LinkedHashMap<>();

    public RoleCatalog(List<RoleTemplate> templates, SkillGraph graph) {
        for (var template : templates) {
            for (var requirement : template.requirements()) {
                if (!graph.contains(requirement.skillId())) {
                    throw new UnknownSkillException(requirement.skillId());
                }
            }
            if (roles.putIfAbsent(template.id(), template) != null) {
                throw new IllegalArgumentException("Duplicate role id " + template.id());
            }
        }
    }

    public List<RoleTemplate> all() {
        return List.copyOf(roles.values());
    }

    public Optional<RoleTemplate> find(String id) {
        return Optional.ofNullable(roles.get(id));
    }

    public RoleTemplate get(String id) {
        return find(id).orElseThrow(() -> new UnknownRoleException(id));
    }
}
