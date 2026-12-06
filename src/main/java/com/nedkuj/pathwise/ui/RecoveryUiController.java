package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.agent.CoachRateLimited;
import com.nedkuj.pathwise.agent.DrillsDisabledException;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.recovery.InvalidRecoveryException;
import com.nedkuj.pathwise.agent.recovery.RecoveryApply;
import com.nedkuj.pathwise.agent.recovery.RecoveryCoach;
import com.nedkuj.pathwise.agent.recovery.RecoveryRequest;
import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.path.LearningPathService;
import com.nedkuj.pathwise.skill.Level;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The "Missed a week?" card on the progress page: propose a tighter plan, accept it, undo it. */
@Controller
@RequestMapping("/profiles/{id}/recovery")
class RecoveryUiController {

    private final RecoveryCoach coach;
    private final LearningPathService paths;
    private final Clock clock;

    RecoveryUiController(RecoveryCoach coach, LearningPathService paths, Clock clock) {
        this.coach = coach;
        this.paths = paths;
        this.clock = clock;
    }

    @CoachRateLimited
    @PostMapping
    String propose(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "1") int missedWeeks,
            @RequestParam(defaultValue = "") String note,
            @RequestParam(defaultValue = "NONE") FailureDrill drill,
            RedirectAttributes redirect) {
        var request = new RecoveryRequest(Math.clamp(missedWeeks, 1, 8), note.length() > 300 ? note.substring(0, 300) : note);
        try {
            redirect.addFlashAttribute("recovery", coach.propose(id, request, drill));
        } catch (DrillsDisabledException e) {
            redirect.addFlashAttribute("toast", Toast.error("Drills are off", e.getMessage()));
        }
        return redirectToProgress(id);
    }

    /**
     * Applies an accepted plan. Lowered skills come as {@code skillId:LEVEL}; Undo on the toast
     * brings the dropped skills back and raises the lowered ones again.
     */
    @PostMapping("/apply")
    String apply(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "") List<Integer> drop,
            @RequestParam(defaultValue = "") List<String> lower,
            RedirectAttributes redirect) {
        var parsed = lower.stream().filter(value -> value.contains(":")).map(RecoveryUiController::lowered).toList();
        if (parsed.stream().anyMatch(Optional::isEmpty)) {
            redirect.addFlashAttribute("toast", Toast.error("Plan not applied", "The plan came back garbled. Ask the coach again."));
            return redirectToProgress(id);
        }
        var lowered = parsed.stream().map(Optional::orElseThrow).toList();
        var started = clock.instant();
        try {
            coach.apply(id, new RecoveryApply(drop, lowered));
            var change = paths.path(id).lastChange();
            var toast = change != null && !change.at().isBefore(started)
                    ? Toast.replanned(change)
                    : Toast.info("Saved", "Your path did not need to change.");
            var undo = new Toast.Undo("/profiles/%s/recovery/undo".formatted(id), Map.of(
                    "restore", join(drop),
                    "raise", join(lowered.stream().map(Requirement::skillId).toList())));
            redirect.addFlashAttribute("toast", toast.withUndo(undo));
        } catch (InvalidRecoveryException e) {
            redirect.addFlashAttribute("toast", Toast.error("Plan not applied", e.getMessage()));
        }
        return redirectToProgress(id);
    }

    /** Reads one {@code skillId:LEVEL} pair, or nothing when the form sent something else. */
    private static Optional<Requirement> lowered(String value) {
        var colon = value.indexOf(':');
        try {
            return Optional.of(new Requirement(
                    Integer.parseInt(value.substring(0, colon)), Level.valueOf(value.substring(colon + 1))));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    @PostMapping("/undo")
    String undo(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "") List<Integer> restore,
            @RequestParam(defaultValue = "") List<Integer> raise,
            RedirectAttributes redirect) {
        coach.undo(id, restore, raise);
        redirect.addFlashAttribute("toast", Toast.info("Plan restored", "Your goal is back to what it was."));
        return redirectToProgress(id);
    }

    private static String join(List<Integer> ids) {
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private static String redirectToProgress(UUID id) {
        return "redirect:/profiles/" + id + JourneyStep.PROGRESS.pagePath();
    }
}
