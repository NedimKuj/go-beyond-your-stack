package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.agent.ask.CoachConversation;
import com.nedkuj.pathwise.path.LearningPathService;
import com.nedkuj.pathwise.profile.ProfileService;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

/**
 * What every journey page shows around its own content: who, which goal, how far, the stepper, and
 * the conversation with the coach so far.
 */
@Component
class JourneyHeader {

    private final ProfileService profiles;
    private final LearningPathService paths;
    private final GoalLabels goalLabels;
    private final CoachConversation conversation;

    JourneyHeader(
            ProfileService profiles, LearningPathService paths, GoalLabels goalLabels, CoachConversation conversation) {
        this.profiles = profiles;
        this.paths = paths;
        this.goalLabels = goalLabels;
        this.conversation = conversation;
    }

    void addTo(UUID id, Model model) {
        var profile = profiles.get(id);
        model.addAttribute("profile", profile);
        model.addAttribute("goalTitle", goalLabels.describe(profile.goal()));
        model.addAttribute("goalKind", goalLabels.kind(profile.goal()));
        model.addAttribute("progress", paths.progress(id));
        model.addAttribute("steps", JourneyStep.values());
        model.addAttribute("coachHistory", conversation.history(id));
    }

    static String view(Model model, JourneyStep step) {
        model.addAttribute("step", step);
        return "journey/" + step.name().toLowerCase(Locale.ROOT);
    }
}
