package com.nedkuj.pathwise.goal;

import java.util.List;

/**
 * A role and the skills it takes, curated by hand so goals resolve without an LLM.
 *
 * @param keywords lower-case words that point to this role in a free-text goal, used when the LLM
 *     cannot map the goal
 */
public record RoleTemplate(
        String id, String name, String description, List<String> keywords, List<Requirement> requirements) {

    public RoleTemplate {
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
        requirements = List.copyOf(requirements);
    }
}
