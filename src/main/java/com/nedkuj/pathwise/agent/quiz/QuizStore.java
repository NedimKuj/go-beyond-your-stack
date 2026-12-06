package com.nedkuj.pathwise.agent.quiz;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Open check-ins, in memory: a quiz is short-lived and its key points must not reach the browser.
 * A quiz can be answered once, within a few hours.
 */
@Component
class QuizStore {

    private static final Duration LIFETIME = Duration.ofHours(3);
    private static final int MAX_OPEN = 1000;

    private final Clock clock;
    private final Map<UUID, OpenQuiz> open = new ConcurrentHashMap<>();

    QuizStore(Clock clock) {
        this.clock = clock;
    }

    UUID put(UUID profileId, int skillId, List<QuizQuestion> questions) {
        var now = clock.instant();
        open.values().removeIf(quiz -> quiz.expiresAt().isBefore(now));
        if (open.size() >= MAX_OPEN) {
            // Drop the quiz closest to expiring rather than every open one.
            open.entrySet().stream()
                    .min(Map.Entry.comparingByValue(Comparator.comparing(OpenQuiz::expiresAt)))
                    .ifPresent(oldest -> open.remove(oldest.getKey()));
        }
        var id = UUID.randomUUID();
        open.put(id, new OpenQuiz(profileId, skillId, questions, now.plus(LIFETIME)));
        return id;
    }

    /** Takes the quiz out of the store, so it can be answered only once. */
    Optional<OpenQuiz> take(UUID profileId, UUID quizId) {
        var quiz = open.get(quizId);
        if (quiz == null || !quiz.profileId().equals(profileId) || quiz.expiresAt().isBefore(clock.instant())) {
            return Optional.empty();
        }
        return Optional.ofNullable(open.remove(quizId));
    }

    record OpenQuiz(UUID profileId, int skillId, List<QuizQuestion> questions, Instant expiresAt) {
    }
}
