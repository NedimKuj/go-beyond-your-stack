package com.nedkuj.pathwise.goal;

import java.util.List;

/** A role and the skills it takes, curated by hand so goals resolve without an LLM. */
public record RoleTemplate(String id, String name, String description, List<Requirement> requirements) {

    public RoleTemplate {
        requirements = List.copyOf(requirements);
    }
}
