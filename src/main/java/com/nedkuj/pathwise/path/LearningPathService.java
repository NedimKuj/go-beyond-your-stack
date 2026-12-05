package com.nedkuj.pathwise.path;

import com.nedkuj.pathwise.gap.GapAnalyzer;
import com.nedkuj.pathwise.profile.Profile;
import com.nedkuj.pathwise.profile.ProfileChangedEvent;
import com.nedkuj.pathwise.profile.ProfileService;
import com.nedkuj.pathwise.skill.Level;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps each profile's learning path: builds it from the gap, marks steps done, and replans
 * whenever the profile changes, recording what the change did to the remaining path.
 */
@Service
@Transactional
public class LearningPathService {

    private final ProfileService profiles;
    private final GapAnalyzer analyzer;
    private final LearningPathPlanner planner;
    private final LearningPlanRepository plans;
    private final Clock clock;

    public LearningPathService(
            ProfileService profiles,
            GapAnalyzer analyzer,
            LearningPathPlanner planner,
            LearningPlanRepository plans,
            Clock clock) {
        this.profiles = profiles;
        this.analyzer = analyzer;
        this.planner = planner;
        this.plans = plans;
        this.clock = clock;
    }

    public LearningPath path(UUID profileId) {
        var plan = planFor(profiles.get(profileId));
        int remaining = plan.remainingHours();
        return new LearningPath(
                plan.profileId(),
                plan.steps(),
                plan.doneHours() + remaining,
                remaining,
                plan.hoursPerWeek(),
                plan.weeksRemaining(),
                finishDate(plan),
                plan.lastChange());
    }

    public ProgressReport progress(UUID profileId) {
        return report(planFor(profiles.get(profileId)), null);
    }

    /**
     * Marks the step for {@code skillId} done and records the new level on the profile. Steps must be
     * done after their prerequisites; marking a finished step again changes nothing.
     */
    public ProgressReport completeStep(UUID profileId, int skillId) {
        var plan = planFor(profiles.get(profileId));
        var step = plan.todo().stream()
                .filter(candidate -> candidate.skill().id() == skillId)
                .findFirst();
        if (step.isEmpty()) {
            if (plan.done().stream().anyMatch(done -> done.skill().id() == skillId)) {
                return report(plan, null);
            }
            throw new StepNotFoundException(skillId);
        }

        var todo = step.get();
        requirePrerequisitesDone(plan, todo);

        plans.save(plan.replaceStep(todo, todo.markDone(clock.instant())));
        profiles.raiseSkill(profileId, skillId, todo.targetLevel());
        return report(planFor(profiles.get(profileId)), todo);
    }

    /**
     * Puts the steps still to do in the order given. The order must name every remaining step once
     * and keep each step after its prerequisites; later replans follow it as far as they can.
     *
     * @throws InvalidStepOrderException if the order leaves a step out, names an unknown one or
     *     breaks a prerequisite
     */
    public LearningPath reorder(UUID profileId, List<Integer> skillIds) {
        var plan = planFor(profiles.get(profileId));
        var problems = planner.problemsWith(plan.todo(), skillIds);
        if (!problems.isEmpty()) {
            throw new InvalidStepOrderException(problems);
        }
        plans.save(plan.reorder(planner.arrange(plan.todo(), skillIds), new StepOrder(skillIds, clock.instant())));
        return path(profileId);
    }

    /** The steps still to do, in their current order. */
    public List<PathStep> todo(UUID profileId) {
        return planFor(profiles.get(profileId)).todo();
    }

    /**
     * The step for {@code skillId}, if it can be marked done now: it is still to do and every
     * prerequisite is done.
     *
     * @throws StepNotFoundException if the path has no such step still to do
     * @throws PrerequisitesNotDoneException if a prerequisite is still to do
     */
    public PathStep stepReadyToComplete(UUID profileId, int skillId) {
        var plan = planFor(profiles.get(profileId));
        var step = plan.todo().stream()
                .filter(candidate -> candidate.skill().id() == skillId)
                .findFirst()
                .orElseThrow(() -> new StepNotFoundException(skillId));
        requirePrerequisitesDone(plan, step);
        return step;
    }

    private static void requirePrerequisitesDone(LearningPlan plan, PathStep step) {
        Set<Integer> pendingIds = plan.todo().stream().map(pending -> pending.skill().id()).collect(Collectors.toSet());
        List<Prerequisite> pending = step.prerequisites().stream()
                .filter(prerequisite -> pendingIds.contains(prerequisite.id()))
                .toList();
        if (!pending.isEmpty()) {
            throw new PrerequisitesNotDoneException(step.skill(), pending);
        }
    }

    @EventListener
    void onProfileChanged(ProfileChangedEvent event) {
        replan(event.profile(), event.cause());
    }

    private LearningPlan planFor(Profile profile) {
        return plans.findByProfileId(profile.id()).orElseGet(() -> replan(profile, "Path created"));
    }

    private LearningPlan replan(Profile profile, String cause) {
        var existing = plans.findByProfileId(profile.id());
        var preferred = existing.map(LearningPlan::preferredOrder).orElse(List.of());
        var todo = planner.plan(analyzer.analyze(profile), preferred);
        if (existing.isEmpty()) {
            return plans.save(LearningPlan.create(profile.id(), todo, profile.hoursPerWeek()));
        }
        var old = existing.get();
        var change = compare(old, todo, profile.hoursPerWeek(), cause);
        var lastChange = change.changesSteps() || change.changesTime() ? change : old.lastChange();
        var steps = Stream.concat(old.done().stream(), todo.stream()).toList();
        return plans.save(old.replan(steps, profile.hoursPerWeek(), lastChange));
    }

    private PathChange compare(LearningPlan old, List<PathStep> todo, int hoursPerWeek, String cause) {
        Map<Integer, PathStep> before = bySkill(old.todo());
        Map<Integer, PathStep> after = bySkill(todo);

        var added = todo.stream().filter(step -> !before.containsKey(step.skill().id())).map(PathStep::skill).toList();
        var dropped = old.todo().stream()
                .filter(step -> !after.containsKey(step.skill().id()))
                .map(PathStep::skill)
                .toList();
        var retargeted = todo.stream()
                .filter(step -> before.containsKey(step.skill().id()))
                .filter(step -> before.get(step.skill().id()).targetLevel() != step.targetLevel())
                .map(PathStep::skill)
                .toList();

        int hoursAfter = todo.stream().mapToInt(PathStep::estimatedHours).sum();
        return new PathChange(
                cause,
                clock.instant(),
                added,
                dropped,
                retargeted,
                old.remainingHours(),
                hoursAfter,
                old.weeksRemaining(),
                LearningPlan.weeksFor(hoursAfter, hoursPerWeek));
    }

    private static Map<Integer, PathStep> bySkill(List<PathStep> steps) {
        return steps.stream().collect(Collectors.toMap(step -> step.skill().id(), Function.identity()));
    }

    private ProgressReport report(LearningPlan plan, PathStep justCompleted) {
        int remaining = plan.remainingHours();
        int all = plan.doneHours() + remaining;
        int percent = all == 0 ? 100 : plan.doneHours() * 100 / all;
        var next = plan.nextStep();
        return new ProgressReport(
                plan.profileId(),
                plan.done().size(),
                plan.steps().size(),
                percent,
                next.orElse(null),
                remaining,
                plan.weeksRemaining(),
                finishDate(plan),
                next.isEmpty(),
                summary(plan, justCompleted),
                plan.lastChange());
    }

    private LocalDate finishDate(LearningPlan plan) {
        return LocalDate.now(clock).plusDays(Math.ceilDiv(plan.remainingHours() * 7, plan.hoursPerWeek()));
    }

    private static String summary(LearningPlan plan, PathStep justCompleted) {
        var text = new StringBuilder();
        if (justCompleted != null) {
            text.append("%s done, you are now %s. ".formatted(
                    justCompleted.skill().name(), prose(justCompleted.targetLevel())));
        }
        var next = plan.nextStep();
        if (next.isEmpty()) {
            return text.append(plan.steps().isEmpty()
                    ? "You already have every skill this goal needs."
                    : "All %d steps are done: you have reached your goal.".formatted(plan.steps().size()))
                    .toString();
        }
        var step = next.get();
        return text.append("Next: %s, from %s to %s, about %d h. %d h left, about %d weeks at %d h a week."
                        .formatted(
                                step.skill().name(),
                                prose(step.fromLevel()),
                                prose(step.targetLevel()),
                                step.estimatedHours(),
                                plan.remainingHours(),
                                plan.weeksRemaining(),
                                plan.hoursPerWeek()))
                .toString();
    }

    private static String prose(Level level) {
        return level.name().toLowerCase(Locale.ROOT);
    }
}
