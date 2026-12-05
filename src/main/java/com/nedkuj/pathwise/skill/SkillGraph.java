package com.nedkuj.pathwise.skill;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The skills Pathwise knows about, with the prerequisites between them. Built once at startup and
 * immutable afterwards, so it is safe to share between requests.
 */
public final class SkillGraph {

    private final Map<Integer, Skill> skills;

    public SkillGraph(Collection<Skill> skills) {
        this.skills = skills.stream()
                .collect(Collectors.toMap(Skill::id, Function.identity(), (a, b) -> {
                    throw new IllegalArgumentException("Duplicate skill id " + a.id());
                }, LinkedHashMap::new));
        checkPrerequisitesExist();
        checkNoCycles();
    }

    public List<Skill> all() {
        return List.copyOf(skills.values());
    }

    public Optional<Skill> find(int id) {
        return Optional.ofNullable(skills.get(id));
    }

    public Skill get(int id) {
        var skill = skills.get(id);
        if (skill == null) {
            throw new UnknownSkillException(id);
        }
        return skill;
    }

    /**
     * Checks that {@code id} names a skill in the graph.
     *
     * @throws UnknownSkillException if it does not
     */
    public void requireKnown(int id) {
        if (!contains(id)) {
            throw new UnknownSkillException(id);
        }
    }

    public boolean contains(int id) {
        return skills.containsKey(id);
    }

    private void checkPrerequisitesExist() {
        for (var skill : skills.values()) {
            for (int prerequisite : skill.prerequisiteIds()) {
                if (!skills.containsKey(prerequisite)) {
                    throw new IllegalArgumentException(
                            "Skill %d lists unknown prerequisite %d".formatted(skill.id(), prerequisite));
                }
            }
        }
    }

    private void checkNoCycles() {
        Set<Integer> done = new HashSet<>();
        for (int id : skills.keySet()) {
            visit(id, new HashSet<>(), done);
        }
    }

    private void visit(int id, Set<Integer> onPath, Set<Integer> done) {
        if (done.contains(id)) {
            return;
        }
        if (!onPath.add(id)) {
            throw new IllegalArgumentException("Prerequisite cycle through skill " + id);
        }
        for (int prerequisite : skills.get(id).prerequisiteIds()) {
            visit(prerequisite, onPath, done);
        }
        onPath.remove(id);
        done.add(id);
    }
}
