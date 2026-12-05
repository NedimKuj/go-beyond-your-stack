package com.nedkuj.pathwise.resource;

import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The curated learning resources per skill, checked at startup: every skill must exist, every link
 * must be https and absolute, and every resource needs a title.
 */
public final class ResourceCatalog {

    private final SkillGraph graph;
    private final Map<Integer, List<LearningResource>> bySkill;

    public ResourceCatalog(List<Entry> entries, SkillGraph graph) {
        this.graph = graph;
        for (var entry : entries) {
            graph.requireKnown(entry.skillId());
            for (var resource : entry.resources()) {
                if (resource.title() == null || resource.title().isBlank()) {
                    throw new IllegalArgumentException("Resource without a title for skill " + entry.skillId());
                }
                if (!"https".equals(resource.url().getScheme()) || resource.url().getHost() == null) {
                    throw new IllegalArgumentException("Resource link must be an https URL: " + resource.url());
                }
            }
        }
        this.bySkill = entries.stream()
                .collect(Collectors.toUnmodifiableMap(Entry::skillId, Entry::resources, (a, b) -> {
                    throw new IllegalArgumentException("Skill listed twice in the resource catalog");
                }));
    }

    /** Resources for a skill, best first; empty when the catalog has none. */
    public List<LearningResource> forSkill(int skillId) {
        return bySkill.getOrDefault(skillId, List.of());
    }

    /** A skill with its resources, or empty if the graph has no such skill. */
    public Optional<SkillResources> about(int skillId) {
        return graph.find(skillId).map(skill -> new SkillResources(skill.ref(), forSkill(skillId)));
    }

    /** One skill's resources as the catalog file lists them. */
    public record Entry(int skillId, List<LearningResource> resources) {

        public Entry {
            resources = List.copyOf(resources);
        }
    }
}
