package com.nedkuj.pathwise.agent.ask;

import com.nedkuj.pathwise.gap.GapItem;
import com.nedkuj.pathwise.gap.GapReason;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Answers a question from the facts alone, for when Claude can't: where a named catalog skill
 * stands, that a skill outside the catalog can't be judged without Claude, or what is on the path
 * and why.
 */
final class FactsCoach {

    /** "What about Kafka?", "How about Rust", "Do I need Kafka?", "Should I learn Kafka". */
    private static final Pattern ASKED_ABOUT = Pattern.compile(
            "(?i)\\b(?:what about|how about|do i need|should i learn)\\s+([\\p{L}\\p{N}][\\p{L}\\p{N}.+#-]*(?:\\s[\\p{L}\\p{N}.+#-]+){0,2})");
    private static final int MAX_LISTED = 6;

    private FactsCoach() {
    }

    static CoachReply answer(String question, PathFacts facts, List<SkillFact> mentioned) {
        if (!mentioned.isEmpty()) {
            var subject = mentioned.getFirst();
            var reply = mentioned.stream().map(SkillFact::detail).collect(Collectors.joining(" "));
            var relevance = subject.standing().neededByGoal() ? Relevance.NEEDED : Relevance.OPEN;
            return new CoachReply(reply, subject, null, relevance, List.of());
        }
        var matcher = ASKED_ABOUT.matcher(question.strip());
        if (matcher.find()) {
            var other = matcher.group(1).replaceAll("[?.!]+$", "").strip();
            return new CoachReply(("%s is not in Pathwise's skill catalog, so it is not on your path, and the "
                    + "built-in rules can't judge how it fits your goal. The AI coach can, once it is reachable again.")
                    .formatted(other), null, other, Relevance.OPEN, List.of());
        }
        return new CoachReply(overview(facts), null, null, Relevance.OPEN, List.of());
    }

    /** What is on the path and why, for questions that name no skill. */
    private static String overview(PathFacts facts) {
        var missing = facts.gap().missing();
        if (missing.isEmpty()) {
            return "Nothing is missing: you already have every skill your goal needs. Ask about a skill by name "
                    + "to see where it stands.";
        }
        var text = new StringBuilder("Your path has %d %s to learn, about %d hours: %s."
                .formatted(missing.size(), missing.size() == 1 ? "skill" : "skills", facts.gap().totalHours(),
                        names(missing)));
        var prerequisites = missing.stream().filter(item -> item.reason() == GapReason.PREREQUISITE).toList();
        if (!prerequisites.isEmpty()) {
            text.append(prerequisites.size() == 1
                    ? " %s is on it because other skills on the path build on it.".formatted(names(prerequisites))
                    : " %s are on it because other skills on the path build on them.".formatted(names(prerequisites)));
        }
        if (!facts.gap().covered().isEmpty()) {
            text.append(" You already cover %d of the skills the goal asks for.".formatted(facts.gap().covered().size()));
        }
        text.append(" Skills your goal doesn't ask for are not on the path; ask about one by name to see why.");
        return text.toString();
    }

    private static String names(List<GapItem> items) {
        var names = items.stream().map(item -> item.skill().name()).limit(MAX_LISTED).toList();
        var more = items.size() - names.size();
        var joined = switch (names.size()) {
            case 0 -> "";
            case 1 -> names.getFirst();
            default -> String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.getLast();
        };
        return more > 0 ? joined + " and %d more".formatted(more) : joined;
    }
}
