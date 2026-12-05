package com.nedkuj.pathwise.agent;

import com.nedkuj.pathwise.skill.SkillRef;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** Finds skill names typed in free text, for the fallbacks that work without the LLM. */
public final class SkillMentions {

    /** Names this short (AI, QA) are matched case-sensitively, so ordinary words do not hit them. */
    private static final int CASE_SENSITIVE_UP_TO = 2;
    private static final int MIN_SHORT_NAME = 4;

    private SkillMentions() {
    }

    /** A skill named in the text, and where its name first starts. */
    public record Mention(SkillRef skill, int at) {
    }

    /**
     * The skills from {@code candidates} named in {@code text}, in the order they are first named. A
     * name inside a longer one ("Java" in "JavaScript") does not count; the first word of a longer
     * name ("Spring" for "Spring Boot") does.
     */
    public static List<Mention> in(String text, Collection<SkillRef> candidates) {
        return candidates.stream()
                .flatMap(skill -> find(text, skill.name())
                        .or(() -> shortName(skill.name()).flatMap(name -> find(text, name)))
                        .map(at -> new Mention(skill, at))
                        .stream())
                .sorted(Comparator.comparingInt(Mention::at))
                .toList();
    }

    private static Optional<Integer> find(String text, String name) {
        var matcher = pattern(name).matcher(text);
        return matcher.find() ? Optional.of(matcher.start()) : Optional.empty();
    }

    /** The first word of a longer name, such as "Spring" for "Spring Boot", when it is long enough to mean something. */
    private static Optional<String> shortName(String name) {
        int space = name.indexOf(' ');
        return space >= MIN_SHORT_NAME ? Optional.of(name.substring(0, space)) : Optional.empty();
    }

    static Pattern pattern(String name) {
        var regex = "(?<![\\p{L}\\p{N}])" + Pattern.quote(name) + "(?![\\p{L}\\p{N}+#])";
        return name.length() > CASE_SENSITIVE_UP_TO
                ? Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
                : Pattern.compile(regex);
    }
}
