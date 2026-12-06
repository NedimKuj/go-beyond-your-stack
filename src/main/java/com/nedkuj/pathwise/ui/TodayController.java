package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.agent.CoachRateLimited;
import com.nedkuj.pathwise.agent.DrillsDisabledException;
import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.bite.BiteCoach;
import com.nedkuj.pathwise.daily.DailyRoutineService;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The "minutes a day before standup" page: start the routine, see today's bite, log it. */
@Controller
@RequestMapping("/profiles/{id}")
class TodayController {

    /** Session lengths offered on the page; the API takes anything from 5 to 120. */
    static final List<Integer> MINUTE_OPTIONS = List.of(10, 15, 20, 25, 30, 45, 60);

    private static final DateTimeFormatter FINISH_DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final JourneyHeader header;
    private final DailyRoutineService routines;
    private final BiteCoach coach;

    TodayController(JourneyHeader header, DailyRoutineService routines, BiteCoach coach) {
        this.header = header;
        this.routines = routines;
        this.coach = coach;
    }

    @ModelAttribute
    void header(@PathVariable UUID id, Model model) {
        header.addTo(id, model);
    }

    @GetMapping("/today")
    String today(@PathVariable UUID id, Model model) {
        var routine = routines.find(id);
        model.addAttribute("minuteOptions", MINUTE_OPTIONS);
        model.addAttribute("routine", routine.orElse(null));
        model.addAttribute("bite", routine.map(found -> routines.today(id)).orElse(null));
        return JourneyHeader.view(model, JourneyStep.TODAY);
    }

    /**
     * The coach's plan for today's bite, as a card the Today page loads after it is shown. Renders
     * nothing once the path is finished or the routine is off.
     */
    @CoachRateLimited
    @GetMapping("/today/plan")
    String plan(@PathVariable UUID id, @RequestParam(defaultValue = "NONE") FailureDrill drill, Model model) {
        if (routines.find(id).isEmpty()) {
            return "fragments/bite :: none";
        }
        try {
            var plan = coach.plan(id, drill);
            plan.ifPresent(found -> model.addAttribute("plan", found));
            return plan.isPresent() ? "fragments/bite :: plan" : "fragments/bite :: none";
        } catch (DrillsDisabledException e) {
            return "fragments/bite :: none";
        }
    }

    @PostMapping("/routine")
    String start(@PathVariable UUID id, @RequestParam int minutesPerDay, RedirectAttributes redirect) {
        var minutes = Math.clamp(minutesPerDay, 5, 120);
        var bite = routines.start(id, minutes);
        redirect.addFlashAttribute("toast", Toast.success(
                "%d minutes a day".formatted(minutes),
                "Your path now runs on short workday sessions, done by %s."
                        .formatted(bite.finishOn().format(FINISH_DATE))));
        return redirectToToday(id);
    }

    @PostMapping("/routine/stop")
    String stop(@PathVariable UUID id, RedirectAttributes redirect) {
        routines.stop(id);
        redirect.addFlashAttribute("toast", Toast.info(
                "Daily mode off", "Your path and progress stay as they are. Turn it back on any time."));
        return redirectToToday(id);
    }

    @PostMapping("/today/done")
    String done(@PathVariable UUID id, RedirectAttributes redirect) {
        var bite = routines.logSession(id);
        redirect.addFlashAttribute("toast", Toast.success("Bite logged", bite.message()));
        redirect.addFlashAttribute("justLogged", true);
        return redirectToToday(id);
    }

    private static String redirectToToday(UUID id) {
        return "redirect:/profiles/" + id + JourneyStep.TODAY.pagePath();
    }
}
