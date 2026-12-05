package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.skill.Skill;
import com.nedkuj.pathwise.skill.SkillGraph;
import com.nedkuj.pathwise.skill.SkillRef;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * The skill graph arranged for a {@code <select>}: one group per top-level category that has
 * children, and the standalone skills together at the end.
 */
@Component
class SkillOptions {

    static final String STANDALONE = "More skills";

    private final List<SkillGroup> groups;

    SkillOptions(SkillGraph graph) {
        Map<String, List<SkillRef>> byRoot = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (var skill : graph.all()) {
            byRoot.computeIfAbsent(root(skill, graph).name(), category -> new ArrayList<>()).add(skill.ref());
        }
        var standalone = byRoot.values().stream()
                .filter(skills -> skills.size() == 1)
                .flatMap(List::stream)
                .sorted(Comparator.comparing(SkillRef::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
        var grouped = byRoot.entrySet().stream()
                .filter(entry -> entry.getValue().size() > 1)
                .map(entry -> new SkillGroup(entry.getKey(), entry.getValue().stream()
                        .sorted(Comparator.comparing(SkillRef::name, String.CASE_INSENSITIVE_ORDER))
                        .toList()));
        this.groups = Stream.concat(grouped, Stream.of(new SkillGroup(STANDALONE, standalone))).toList();
    }

    List<SkillGroup> groups() {
        return groups;
    }

    private static Skill root(Skill skill, SkillGraph graph) {
        var current = skill;
        while (current.parentId() != null) {
            current = graph.get(current.parentId());
        }
        return current;
    }

    record SkillGroup(String name, List<SkillRef> skills) {

        SkillGroup {
            skills = List.copyOf(skills);
        }
    }
}
