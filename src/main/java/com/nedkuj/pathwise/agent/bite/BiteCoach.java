package com.nedkuj.pathwise.agent.bite;

import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.LlmOutcome;
import com.nedkuj.pathwise.daily.DailyRoutineService;
import com.nedkuj.pathwise.daily.TodaysBite;
import com.nedkuj.pathwise.profile.ProfileService;
import com.nedkuj.pathwise.profile.SkillLevel;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.SkillGraph;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Writes today's bite as a concrete plan: timed steps and an outcome the person can check. Claude
 * writes it from the chapter, the task and what the person already knows; when it can't, the lesson
 * plan's own task is laid out instead. A plan Claude wrote is kept for the rest of the session's
 * day, so reloading the page doesn't ask again.
 */
@Service
public class BiteCoach {

    private static final int MAX_CACHED = 500;
    private static final int MAX_KNOWN = 4;

    private final LlmGateway llm;
    private final DailyRoutineService routines;
    private final ProfileService profiles;
    private final SkillGraph graph;
    private final Map<SessionKey, BitePlan> written = new ConcurrentHashMap<>();

    BiteCoach(LlmGateway llm, DailyRoutineService routines, ProfileService profiles, SkillGraph graph) {
        this.llm = llm;
        this.routines = routines;
        this.profiles = profiles;
        this.graph = graph;
    }

    /**
     * The plan for today's session, or empty once the path is finished.
     *
     * @throws com.nedkuj.pathwise.daily.RoutineNotStartedException if the daily routine is off
     * @throws com.nedkuj.pathwise.agent.DrillsDisabledException if a drill is asked for while drills are off
     */
    public Optional<BitePlan> plan(UUID profileId, FailureDrill drill) {
        var bite = routines.today(profileId);
        if (bite.finished()) {
            return Optional.empty();
        }
        var key = SessionKey.of(bite);
        if (drill == FailureDrill.NONE && written.containsKey(key)) {
            return Optional.of(written.get(key));
        }

        var outcome = llm.ask(new BitePlanTask(bite, known(profileId)), drill);
        var draft = switch (outcome) {
            case LlmOutcome.Answered<BitePlanDraft> answered -> answered.value();
            case LlmOutcome.FellBack<BitePlanDraft> fellBack -> LessonPlanBite.of(bite);
        };
        var plan = new BitePlan(bite.step().skill().name(), bite.activity().title(), bite.minutesPerDay(),
                draft.goal(), draft.steps(), draft.doneWhen(), outcome.provenance());
        if (drill == FailureDrill.NONE && plan.provenance().byLlm()) {
            if (written.size() >= MAX_CACHED) {
                written.clear();
            }
            written.put(key, plan);
        }
        return Optional.of(plan);
    }

    /** The person's strongest skills, as "Kotlin (advanced)". */
    private List<String> known(UUID profileId) {
        return profiles.get(profileId).skills().stream()
                .filter(skill -> skill.level() != Level.NONE)
                .sorted(Comparator.comparing(SkillLevel::level).reversed())
                .limit(MAX_KNOWN)
                .map(skill -> "%s (%s)".formatted(
                        graph.get(skill.skillId()).name(), skill.level().name().toLowerCase(Locale.ROOT)))
                .toList();
    }

    /** One session of one lesson on one day: a new day or a new lesson gets a new plan. */
    private record SessionKey(UUID profileId, LocalDate date, int skillId, String lesson, int part, int minutes) {

        static SessionKey of(TodaysBite bite) {
            return new SessionKey(bite.profileId(), bite.date(), bite.step().skill().id(),
                    bite.activity().title(), bite.activity().part(), bite.minutesPerDay());
        }
    }
}
