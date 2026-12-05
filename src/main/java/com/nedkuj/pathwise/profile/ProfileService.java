package com.nedkuj.pathwise.profile;

import com.nedkuj.pathwise.config.PathwiseProperties;
import com.nedkuj.pathwise.goal.GoalResolver;
import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ProfileService {

    private final ProfileRepository repository;
    private final SkillGraph graph;
    private final GoalResolver goals;
    private final PathwiseProperties properties;

    public ProfileService(
            ProfileRepository repository, SkillGraph graph, GoalResolver goals, PathwiseProperties properties) {
        this.repository = repository;
        this.graph = graph;
        this.goals = goals;
        this.properties = properties;
    }

    public Profile create(ProfileRequest request) {
        return repository.save(toProfile(UUID.randomUUID(), request, GoalAdjustments.none()));
    }

    public Profile get(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ProfileNotFoundException(id));
    }

    public List<Profile> list() {
        return repository.findAll();
    }

    /** Replaces a profile. Hand-made goal adjustments survive only while the goal stays the same. */
    public Profile replace(UUID id, ProfileRequest request) {
        var current = get(id);
        var adjustments = current.goal().equals(request.goal()) ? current.adjustments() : GoalAdjustments.none();
        return repository.save(toProfile(id, request, adjustments));
    }

    public Profile addGoalSkill(UUID id, Requirement requirement) {
        graph.get(requirement.skillId());
        var profile = get(id);
        return repository.save(profile.withAdjustments(profile.adjustments().withAdded(requirement)));
    }

    public Profile removeGoalSkill(UUID id, int skillId) {
        graph.get(skillId);
        var profile = get(id);
        return repository.save(profile.withAdjustments(profile.adjustments().withRemoved(skillId)));
    }

    /** Saves a profile changed by another part of the domain, such as a completed path step. */
    public Profile save(Profile profile) {
        return repository.save(profile);
    }

    private Profile toProfile(UUID id, ProfileRequest request, GoalAdjustments adjustments) {
        var seen = new HashSet<Integer>();
        for (var skill : request.skills()) {
            graph.get(skill.skillId());
            if (!seen.add(skill.skillId())) {
                throw new InvalidProfileException("Skill %d is listed more than once".formatted(skill.skillId()));
            }
        }
        goals.requirementsFor(request.goal());
        int hoursPerWeek = request.hoursPerWeek() == null ? properties.defaultHoursPerWeek() : request.hoursPerWeek();
        return new Profile(
                id, request.name().strip(), request.yearsOfExperience(), request.skills(), request.goal(),
                adjustments, hoursPerWeek);
    }
}
