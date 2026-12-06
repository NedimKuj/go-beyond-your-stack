package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.agent.CoachRateLimited;
import com.nedkuj.pathwise.agent.DrillsDisabledException;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.Provenance;
import com.nedkuj.pathwise.agent.skips.SkipExplainer;
import com.nedkuj.pathwise.agent.skips.SkipExplanation;
import com.nedkuj.pathwise.agent.skips.SkipExplanations;
import com.nedkuj.pathwise.gap.GapAnalyzer;
import com.nedkuj.pathwise.gap.GapItem;
import com.nedkuj.pathwise.goal.GoalResolver;
import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.path.LearningPathService;
import com.nedkuj.pathwise.path.PathStep;
import com.nedkuj.pathwise.path.Prerequisite;
import com.nedkuj.pathwise.path.PrerequisitesNotDoneException;
import com.nedkuj.pathwise.path.StepNotFoundException;
import com.nedkuj.pathwise.profile.Profile;
import com.nedkuj.pathwise.profile.ProfileRequest;
import com.nedkuj.pathwise.profile.ProfileService;
import com.nedkuj.pathwise.resource.LearningResource;
import com.nedkuj.pathwise.resource.ResourceCatalog;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillGraph;
import com.nedkuj.pathwise.skill.SkillRef;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The four pages of a profile's journey: profile, gap analysis, learning path and progress, plus the
 * actions that change them. Every action redirects back to a page; htmx swaps in the part that
 * changed and shows the toast.
 */
@Controller
@RequestMapping("/profiles/{id}")
class JourneyController {

    private final ProfileService profiles;
    private final GapAnalyzer gaps;
    private final LearningPathService paths;
    private final GoalResolver goalResolver;
    private final JourneyHeader header;
    private final SkillGraph graph;
    private final SkillOptions skillOptions;
    private final ResourceCatalog resources;
    private final SkipExplainer skipExplainer;
    private final Clock clock;

    JourneyController(
            ProfileService profiles,
            GapAnalyzer gaps,
            LearningPathService paths,
            GoalResolver goalResolver,
            JourneyHeader header,
            SkillGraph graph,
            SkillOptions skillOptions,
            ResourceCatalog resources,
            SkipExplainer skipExplainer,
            Clock clock) {
        this.profiles = profiles;
        this.gaps = gaps;
        this.paths = paths;
        this.goalResolver = goalResolver;
        this.header = header;
        this.graph = graph;
        this.skillOptions = skillOptions;
        this.resources = resources;
        this.skipExplainer = skipExplainer;
        this.clock = clock;
    }

    @ModelAttribute
    void header(@PathVariable UUID id, Model model) {
        header.addTo(id, model);
    }

    @GetMapping
    String profile(@ModelAttribute(name = "profile", binding = false) Profile profile, Model model) {
        var skills = profile.skills().stream()
                .map(skill -> new SkillRow(graph.get(skill.skillId()).ref(), skill.level(), skill.years()))
                .sorted(Comparator.comparing(SkillRow::level).reversed().thenComparing(row -> row.skill().name()))
                .toList();
        var goalSkills = goalResolver.requirementsFor(profile.goal()).stream()
                .map(requirement -> new GoalSkill(graph.get(requirement.skillId()).ref(), requirement.level(),
                        profile.adjustments().isRemoved(requirement.skillId())))
                .toList();
        var added = profile.adjustments().added().stream()
                .map(requirement -> new GoalSkill(graph.get(requirement.skillId()).ref(), requirement.level(), false))
                .toList();
        model.addAttribute("skills", skills);
        model.addAttribute("goalSkills", goalSkills);
        model.addAttribute("addedSkills", added);
        return page(model, JourneyStep.PROFILE);
    }

    @GetMapping("/gaps")
    String gaps(@ModelAttribute(name = "profile", binding = false) Profile profile, Model model) {
        var analysis = gaps.analyze(profile);
        model.addAttribute("gap", analysis);
        model.addAttribute("maxHours", analysis.missing().stream().mapToInt(GapItem::estimatedHours).max().orElse(1));
        model.addAttribute("gapWeeks", Math.ceilDiv(analysis.totalHours(), profile.hoursPerWeek()));
        model.addAttribute("skillGroups", skillOptions.groups());
        model.addAttribute("skips", new SkipExplanations(
                SkipExplanation.factsOnly(analysis.headStarts()), Provenance.rulesOnly()));
        return page(model, JourneyStep.GAPS);
    }

    /** The head starts with the coach's notes added, replacing the facts-only card once the gap page is shown. */
    @CoachRateLimited
    @GetMapping("/gaps/skips")
    String skips(@PathVariable UUID id, @RequestParam(defaultValue = "NONE") FailureDrill drill, Model model) {
        SkipExplanations skips;
        try {
            skips = skipExplainer.explain(id, drill);
        } catch (DrillsDisabledException e) {
            // The facts never depend on Claude, so a refused drill still leaves them on screen.
            skips = new SkipExplanations(
                    SkipExplanation.factsOnly(gaps.analyze(profiles.get(id)).headStarts()), Provenance.rulesOnly());
        }
        if (skips.explanations().isEmpty()) {
            return "fragments/skips :: none";
        }
        model.addAttribute("skips", skips);
        return "fragments/skips :: card(skips=${skips}, loading=false)";
    }

    @GetMapping("/path")
    String path(@PathVariable UUID id, Model model) {
        var path = paths.path(id);
        model.addAttribute("path", path);
        model.addAttribute("timeline", timeline(path.steps()));
        return page(model, JourneyStep.PATH);
    }

    @GetMapping("/progress")
    String progress(@PathVariable UUID id, Model model) {
        var next = paths.progress(id).nextStep();
        model.addAttribute("nextResources", next == null ? List.of() : resources.forSkill(next.skill().id()));
        return page(model, JourneyStep.PROGRESS);
    }

    @PostMapping("/hours")
    String changeHours(
            @PathVariable UUID id,
            @ModelAttribute(name = "profile", binding = false) Profile profile,
            @RequestParam int hoursPerWeek,
            RedirectAttributes redirect) {
        var budget = Math.clamp(hoursPerWeek, 1, 80);
        var request = new ProfileRequest(
                profile.name(), profile.yearsOfExperience(), profile.skills(), profile.goal(), budget);
        return replanned(id, redirect, "", () -> profiles.replace(id, request));
    }

    @PostMapping("/goal/skills")
    String addGoalSkill(
            @PathVariable UUID id, @RequestParam int skillId, @RequestParam Level level, RedirectAttributes redirect) {
        return replanned(id, redirect, "/gaps", () -> profiles.addGoalSkill(id, new Requirement(skillId, level)));
    }

    @PostMapping("/goal/skills/{skillId}/remove")
    String removeGoalSkill(
            @PathVariable UUID id,
            @PathVariable int skillId,
            @ModelAttribute(name = "profile", binding = false) Profile profile,
            RedirectAttributes redirect) {
        // A skill added by hand comes back at the level the person had picked for it.
        var fields = profile.adjustments().added().stream()
                .filter(requirement -> requirement.skillId() == skillId)
                .findFirst()
                .map(requirement -> Map.of("level", requirement.level().name()))
                .orElse(Map.of());
        var undo = new Toast.Undo("/profiles/%s/goal/skills/%d/restore".formatted(id, skillId), fields);
        var toast = replan(id, () -> profiles.removeGoalSkill(id, skillId));
        redirect.addFlashAttribute("toast", toast.withUndo(undo));
        return "redirect:/profiles/" + id + "/gaps";
    }

    /** Takes back a removal, from the Undo button on the toast. */
    @PostMapping("/goal/skills/{skillId}/restore")
    String restoreGoalSkill(
            @PathVariable UUID id,
            @PathVariable int skillId,
            @RequestParam(required = false) Level level,
            RedirectAttributes redirect) {
        Runnable restore = level == null
                ? () -> profiles.restoreGoalSkill(id, skillId)
                : () -> profiles.restoreGoalSkill(id, new Requirement(skillId, level));
        return replanned(id, redirect, "/gaps", restore);
    }

    @PostMapping("/steps/{skillId}/complete")
    String completeStep(
            @PathVariable UUID id,
            @PathVariable int skillId,
            @RequestParam(defaultValue = "PATH") JourneyStep returnTo,
            RedirectAttributes redirect) {
        try {
            var report = paths.completeStep(id, skillId);
            redirect.addFlashAttribute("toast", Toast.success("Step done", report.summary()));
            redirect.addFlashAttribute("justDone", skillId);
        } catch (PrerequisitesNotDoneException | StepNotFoundException e) {
            redirect.addFlashAttribute("toast", Toast.error("Not yet", e.getMessage()));
        }
        return "redirect:/profiles/" + id + returnTo.pagePath();
    }

    private String page(Model model, JourneyStep step) {
        return JourneyHeader.view(model, step);
    }

    private String replanned(UUID id, RedirectAttributes redirect, String pagePath, Runnable change) {
        redirect.addFlashAttribute("toast", replan(id, change));
        return "redirect:/profiles/" + id + pagePath;
    }

    /** Runs a profile change and says what it did to the path. */
    private Toast replan(UUID id, Runnable change) {
        Instant before = clock.instant();
        change.run();
        var lastChange = paths.path(id).lastChange();
        return lastChange != null && !lastChange.at().isBefore(before)
                ? Toast.replanned(lastChange)
                : Toast.info("Saved", "Your path did not need to change.");
    }

    private List<TimelineStep> timeline(List<PathStep> steps) {
        Set<Integer> pending = steps.stream()
                .filter(step -> !step.isDone())
                .map(step -> step.skill().id())
                .collect(Collectors.toSet());
        var next = steps.stream().filter(step -> !step.isDone()).findFirst();
        return IntStream.range(0, steps.size())
                .mapToObj(i -> {
                    var step = steps.get(i);
                    var blockedBy = step.isDone()
                            ? List.<String>of()
                            : step.prerequisites().stream()
                                    .filter(prerequisite -> pending.contains(prerequisite.id()))
                                    .map(Prerequisite::name)
                                    .toList();
                    return new TimelineStep(i + 1, step, next.filter(step::equals).isPresent(), blockedBy,
                            resources.forSkill(step.skill().id()));
                })
                .toList();
    }

    /** A skill on the profile page, with its name resolved. */
    record SkillRow(SkillRef skill, Level level, int years) {
    }

    /** A skill the goal asks for; {@code removed} when the person took it out of the goal. */
    record GoalSkill(SkillRef skill, Level level, boolean removed) {
    }

    /**
     * A path step as the timeline shows it.
     *
     * @param blockedBy names of prerequisites still to do; the step can't be marked done until empty
     * @param resources where to learn the step's skill
     */
    record TimelineStep(
            int number, PathStep step, boolean next, List<String> blockedBy, List<LearningResource> resources) {

        TimelineStep {
            blockedBy = List.copyOf(blockedBy);
            resources = List.copyOf(resources);
        }

        public boolean locked() {
            return !blockedBy.isEmpty();
        }
    }
}
