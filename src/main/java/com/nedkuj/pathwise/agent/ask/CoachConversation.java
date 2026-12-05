package com.nedkuj.pathwise.agent.ask;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * The last questions each profile asked the coach, so the conversation survives moving between
 * journey steps and a follow-up such as "and after that?" can be read against the questions before
 * it. Kept in memory, like the coach's other answers: a restart starts every conversation afresh.
 */
@Component
public class CoachConversation {

    static final int KEPT_PER_PROFILE = 10;
    private static final int MAX_PROFILES = 500;

    private final Map<UUID, Deque<CoachAnswer>> answers = new ConcurrentHashMap<>();

    /** The profile's answers, newest first. */
    public List<CoachAnswer> history(UUID profileId) {
        var kept = answers.get(profileId);
        if (kept == null) {
            return List.of();
        }
        synchronized (kept) {
            return List.copyOf(kept);
        }
    }

    void add(UUID profileId, CoachAnswer answer) {
        if (answers.size() >= MAX_PROFILES && !answers.containsKey(profileId)) {
            answers.clear();
        }
        var kept = answers.computeIfAbsent(profileId, id -> new ArrayDeque<>());
        synchronized (kept) {
            kept.addFirst(answer);
            while (kept.size() > KEPT_PER_PROFILE) {
                kept.removeLast();
            }
        }
    }
}
