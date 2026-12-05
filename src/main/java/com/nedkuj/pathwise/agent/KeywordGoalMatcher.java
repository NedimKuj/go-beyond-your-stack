package com.nedkuj.pathwise.agent;

import com.nedkuj.pathwise.goal.RoleCatalog;
import com.nedkuj.pathwise.goal.RoleTemplate;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.Skill;
import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * The fallback for when the LLM is off or fails: finds skill names typed in the goal and the role
 * template whose keywords and skills fit it best. Plain code, so it always answers the same way.
 */
@Component
class KeywordGoalMatcher {

    /** Names this short (AI, QA) are matched case-sensitively, so ordinary words do not hit them. */
    private static final int CASE_SENSITIVE_UP_TO = 2;
    private static final int NAMED_SKILL_WEIGHT = 2;

    private final SkillGraph graph;
    private final RoleCatalog roles;
    private final Map<Skill, Pattern> skillPatterns = new LinkedHashMap<>();
    private final Map<RoleTemplate, List<Pattern>> rolePatterns = new LinkedHashMap<>();

    KeywordGoalMatcher(SkillGraph graph, RoleCatalog roles) {
        this.graph = graph;
        this.roles = roles;
        for (var skill : graph.all()) {
            skillPatterns.put(skill, wordPattern(skill.name(), skill.name().length() > CASE_SENSITIVE_UP_TO));
        }
        for (var role : roles.all()) {
            rolePatterns.put(role, role.keywords().stream().map(keyword -> wordPattern(keyword, true)).toList());
        }
    }

    Optional<SkillSelection> match(String text) {
        var named = skillPatterns.entrySet().stream()
                .filter(entry -> entry.getValue().matcher(text).find())
                .map(Map.Entry::getKey)
                .toList();
        var namedIds = named.stream().map(Skill::id).collect(Collectors.toSet());

        var role = roles.all().stream()
                .filter(template -> score(template, text, namedIds) > 0)
                .max(Comparator.comparingInt(template -> score(template, text, namedIds)));
        if (role.isEmpty() && named.isEmpty()) {
            return Optional.empty();
        }

        Map<Integer, SuggestedSkill> skills = new LinkedHashMap<>();
        role.ifPresent(template -> template.requirements().forEach(requirement -> skills.put(
                requirement.skillId(),
                new SuggestedSkill(
                        requirement.skillId(),
                        graph.get(requirement.skillId()).name(),
                        requirement.level(),
                        "Part of the %s template".formatted(template.name())))));
        for (var skill : named) {
            var fromRole = skills.get(skill.id());
            var level = fromRole == null ? Level.INTERMEDIATE : fromRole.level();
            skills.put(skill.id(), new SuggestedSkill(skill.id(), skill.name(), level, "Named in your goal"));
        }

        var summary = role.map(template -> roleSummary(template, named.size()))
                .orElseGet(() -> "Found %s named in your goal; no role template matched."
                        .formatted(skills(named.size())));
        return Optional.of(new SkillSelection(summary, new ArrayList<>(skills.values()), List.of()));
    }

    private int score(RoleTemplate role, String text, Set<Integer> namedIds) {
        long keywordHits = rolePatterns.get(role).stream()
                .filter(pattern -> pattern.matcher(text).find())
                .count();
        long namedSkillHits = role.requirements().stream()
                .filter(requirement -> namedIds.contains(requirement.skillId()))
                .count();
        return (int) (keywordHits + NAMED_SKILL_WEIGHT * namedSkillHits);
    }

    private static String roleSummary(RoleTemplate role, int namedCount) {
        return namedCount == 0
                ? "Matched the %s template.".formatted(role.name())
                : "Matched the %s template, plus %s named in your goal.".formatted(role.name(), skills(namedCount));
    }

    private static String skills(int count) {
        return count == 1 ? "1 skill" : count + " skills";
    }

    /** Matches {@code phrase} as a whole word, so "Java" does not hit "JavaScript". */
    private static Pattern wordPattern(String phrase, boolean ignoreCase) {
        var regex = "(?<![\\p{L}\\p{N}])" + Pattern.quote(phrase) + "(?![\\p{L}\\p{N}+#])";
        return ignoreCase
                ? Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
                : Pattern.compile(regex);
    }
}
