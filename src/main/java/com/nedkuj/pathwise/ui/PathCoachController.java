package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.agent.CoachRateLimited;
import com.nedkuj.pathwise.agent.DrillsDisabledException;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.order.OrderRequest;
import com.nedkuj.pathwise.agent.order.StepOrderCoach;
import com.nedkuj.pathwise.path.InvalidStepOrderException;
import com.nedkuj.pathwise.path.LearningPathService;
import com.nedkuj.pathwise.path.PathStep;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The "argue about the order" card on the path page: the coach answers a push-back with a proposal,
 * and the person can take it, with Undo on the toast to go back to the order they had.
 */
@Controller
@RequestMapping("/profiles/{id}/path")
class PathCoachController {

    private final StepOrderCoach coach;
    private final LearningPathService paths;

    PathCoachController(StepOrderCoach coach, LearningPathService paths) {
        this.coach = coach;
        this.paths = paths;
    }

    @CoachRateLimited
    @PostMapping("/discuss")
    String discuss(
            @PathVariable UUID id,
            @Valid @ModelAttribute OrderRequest request,
            BindingResult result,
            @RequestParam(defaultValue = "NONE") FailureDrill drill,
            RedirectAttributes redirect) {
        if (result.hasErrors()) {
            redirect.addFlashAttribute("toast", Toast.error("Say what to change", "Write up to 500 characters."));
            return redirectToPath(id);
        }
        try {
            var proposal = coach.discuss(id, request.message(), drill);
            redirect.addFlashAttribute("orderProposal", proposal);
            redirect.addFlashAttribute("orderText", request.message());
        } catch (DrillsDisabledException e) {
            redirect.addFlashAttribute("toast", Toast.error("Drills are off", e.getMessage()));
        }
        return redirectToPath(id);
    }

    /** Takes the proposed order; Undo on the toast posts the order from before. */
    @PostMapping("/order")
    String reorder(@PathVariable UUID id, @RequestParam List<Integer> skillIds, RedirectAttributes redirect) {
        var before = paths.todo(id).stream()
                .map(step -> String.valueOf(step.skill().id()))
                .collect(Collectors.joining(","));
        try {
            var path = paths.reorder(id, skillIds);
            var first = path.steps().stream().filter(step -> !step.isDone()).findFirst().map(PathStep::skill);
            var message = first.map(skill -> "Up next: %s.".formatted(skill.name())).orElse("Saved.");
            var undo = new Toast.Undo("/profiles/%s/path/order".formatted(id), Map.of("skillIds", before));
            redirect.addFlashAttribute("toast", Toast.success("New order saved", message).withUndo(undo));
        } catch (InvalidStepOrderException e) {
            redirect.addFlashAttribute("toast", Toast.error("Order not saved", e.getMessage()));
        }
        return redirectToPath(id);
    }

    private static String redirectToPath(UUID id) {
        return "redirect:/profiles/" + id + JourneyStep.PATH.pagePath();
    }
}
