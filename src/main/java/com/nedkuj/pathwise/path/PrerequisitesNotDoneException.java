package com.nedkuj.pathwise.path;

import com.nedkuj.pathwise.skill.SkillRef;
import java.util.List;
import java.util.stream.Collectors;

public class PrerequisitesNotDoneException extends RuntimeException {

    public PrerequisitesNotDoneException(SkillRef skill, List<SkillRef> pending) {
        super("Finish %s before %s".formatted(
                pending.stream().map(SkillRef::name).collect(Collectors.joining(", ")), skill.name()));
    }
}
