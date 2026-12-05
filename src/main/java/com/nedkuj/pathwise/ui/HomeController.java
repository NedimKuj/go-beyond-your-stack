package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.goal.RoleGoal;
import com.nedkuj.pathwise.path.LearningPathService;
import com.nedkuj.pathwise.path.ProgressReport;
import com.nedkuj.pathwise.profile.Profile;
import com.nedkuj.pathwise.profile.ProfileRequest;
import com.nedkuj.pathwise.profile.ProfileService;
import com.nedkuj.pathwise.profile.SkillLevel;
import com.nedkuj.pathwise.skill.Level;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The landing page: what Pathwise does, and the profiles saved so far. */
@Controller
class HomeController {

    /** A Kotlin Android developer heading for Java backend work, to show the whole flow in one click. */
    static final ProfileRequest SAMPLE = new ProfileRequest(
            "Sam (sample)",
            5,
            List.of(
                    new SkillLevel(124, Level.ADVANCED, 5),
                    new SkillLevel(110, Level.ADVANCED, 5),
                    new SkillLevel(233, Level.INTERMEDIATE, 5),
                    new SkillLevel(56, Level.BEGINNER, 1),
                    new SkillLevel(92, Level.BEGINNER, 2),
                    new SkillLevel(377, Level.INTERMEDIATE, 3)),
            new RoleGoal("java-backend"),
            8);

    private final ProfileService profiles;
    private final LearningPathService paths;
    private final GoalLabels goals;

    HomeController(ProfileService profiles, LearningPathService paths, GoalLabels goals) {
        this.profiles = profiles;
        this.paths = paths;
        this.goals = goals;
    }

    @GetMapping("/")
    String home(Model model) {
        var cards = profiles.list().stream()
                .map(profile -> new ProfileCard(profile, goals.describe(profile.goal()), paths.progress(profile.id())))
                .toList();
        model.addAttribute("cards", cards);
        model.addAttribute("steps", JourneyStep.values());
        return "index";
    }

    @PostMapping("/profiles/sample")
    String createSample(RedirectAttributes redirect) {
        var profile = profiles.create(SAMPLE);
        redirect.addFlashAttribute("toast", Toast.success(
                "Sample profile ready", "Sam knows Kotlin and Android and wants to become a Java backend developer."));
        return "redirect:/profiles/" + profile.id();
    }

    record ProfileCard(Profile profile, String goal, ProgressReport progress) {
    }
}
