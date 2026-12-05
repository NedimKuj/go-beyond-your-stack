package com.nedkuj.pathwise.profile;

import com.nedkuj.pathwise.config.PathwiseProperties;
import com.nedkuj.pathwise.goal.Goal;
import com.nedkuj.pathwise.goal.GoalResolver;
import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProfileService {

    private final ProfileRepository repository;
    private final SkillGraph graph;
    private final GoalResolver goals;
    private final PathwiseProperties properties;
    private final ApplicationEventPublisher events;

    public ProfileService(
            ProfileRepository repository,
            SkillGraph graph,
            GoalResolver goals,
            PathwiseProperties properties,
            ApplicationEventPublisher events) {
        this.repository = repository;
        this.graph = graph;
        this.goals = goals;
        this.properties = properties;
        this.events = events;
    }

    public Profile create(ProfileRequest request) {
        return save(toProfile(null, request, GoalAdjustments.none()), "Profile created");
    }

    @Transactional(readOnly = true)
    public Profile get(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ProfileNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public List<Profile> list() {
        return repository.findAllByOrderByName();
    }

    /** Replaces a profile. Hand-made goal adjustments survive only while the goal stays the same. */
    public Profile replace(UUID id, ProfileRequest request) {
        var current = get(id);
        var adjustments = current.goal().equals(request.goal()) ? current.adjustments() : GoalAdjustments.none();
        var cause = current.goal().equals(request.goal()) ? "Profile updated" : "Goal changed";
        return save(toProfile(id, request, adjustments), cause);
    }

    /** Replaces only the goal, for example with one interpreted from free text. */
    public Profile changeGoal(UUID id, Goal goal) {
        goals.requirementsFor(goal);
        var profile = get(id);
        return save(profile.withGoal(goal), "Goal changed");
    }

    public Profile addGoalSkill(UUID id, Requirement requirement) {
        graph.get(requirement.skillId());
        var profile = get(id);
        return save(
                profile.withAdjustments(profile.adjustments().withAdded(requirement)),
                "Added %s to the goal".formatted(graph.get(requirement.skillId()).name()));
    }

    public Profile removeGoalSkill(UUID id, int skillId) {
        graph.get(skillId);
        var profile = get(id);
        return save(
                profile.withAdjustments(profile.adjustments().withRemoved(skillId)),
                "Removed %s from the goal".formatted(graph.get(skillId).name()));
    }

    /** Undoes {@link #removeGoalSkill} for a skill that came with the goal. */
    public Profile restoreGoalSkill(UUID id, int skillId) {
        graph.get(skillId);
        var profile = get(id);
        return save(
                profile.withAdjustments(profile.adjustments().withRestored(skillId)),
                "Restored %s to the goal".formatted(graph.get(skillId).name()));
    }

    /** Undoes {@link #removeGoalSkill} for a skill the person had added by hand, at the level they had chosen. */
    public Profile restoreGoalSkill(UUID id, Requirement requirement) {
        graph.get(requirement.skillId());
        var profile = get(id);
        return save(
                profile.withAdjustments(profile.adjustments().withAdded(requirement)),
                "Restored %s to the goal".formatted(graph.get(requirement.skillId()).name()));
    }

    /**
     * Makes the goal smaller in one change, so the path replans once: drops some goal skills and
     * settles for a lower level of others.
     */
    public Profile tightenGoal(UUID id, List<Integer> dropped, List<Requirement> lowered, String cause) {
        var profile = get(id);
        var adjustments = profile.adjustments();
        for (int skillId : dropped) {
            graph.get(skillId);
            adjustments = adjustments.withRemoved(skillId);
        }
        for (var requirement : lowered) {
            graph.get(requirement.skillId());
            adjustments = adjustments.withLowered(requirement);
        }
        return save(profile.withAdjustments(adjustments), cause);
    }

    /** Takes back {@link #tightenGoal}: the dropped skills return and the lowered ones aim for the goal's level again. */
    public Profile loosenGoal(UUID id, List<Integer> restored, List<Integer> raised, String cause) {
        var profile = get(id);
        var adjustments = profile.adjustments();
        for (int skillId : restored) {
            adjustments = adjustments.withRestored(skillId);
        }
        for (int skillId : raised) {
            adjustments = adjustments.withoutLowering(skillId);
        }
        return save(profile.withAdjustments(adjustments), cause);
    }

    /** Changes only the weekly time budget, for example when a daily routine sets the pace. */
    public Profile changeHoursPerWeek(UUID id, int hoursPerWeek, String cause) {
        return save(get(id).withHoursPerWeek(hoursPerWeek), cause);
    }

    /** Records that the person reached {@code level} in a skill, for example by finishing a path step. */
    public Profile raiseSkill(UUID id, int skillId, Level level) {
        var profile = get(id);
        return save(
                profile.withSkillRaisedTo(skillId, level),
                "Reached %s in %s".formatted(level, graph.get(skillId).name()));
    }

    private Profile save(Profile profile, String cause) {
        var saved = repository.save(profile);
        events.publishEvent(new ProfileChangedEvent(saved, cause));
        return saved;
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
