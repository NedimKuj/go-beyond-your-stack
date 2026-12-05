package com.nedkuj.pathwise.resource;

import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;

/** Where to learn one skill, best first. */
public record SkillResources(SkillRef skill, List<LearningResource> resources) {

    public SkillResources {
        resources = List.copyOf(resources);
    }
}
