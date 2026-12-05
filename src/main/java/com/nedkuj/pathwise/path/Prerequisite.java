package com.nedkuj.pathwise.path;

import com.nedkuj.pathwise.skill.SkillRef;
import org.springframework.data.relational.core.mapping.Table;

/** A skill that has to be learned before a step can start. */
@Table("path_step_prerequisite")
public record Prerequisite(int id, String name) {

    static Prerequisite of(SkillRef skill) {
        return new Prerequisite(skill.id(), skill.name());
    }
}
