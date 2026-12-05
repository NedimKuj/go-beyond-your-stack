package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Splits AI coach text into plain text and code, so templates can show code in a code font without
 * ever rendering the text as HTML. Code is marked the way the coach is asked to write it: a
 * {@code `name`} in backticks inline, or a block fenced with three backticks. A block left open,
 * for example by the length cap, runs to the end of the text; a lone backtick stays as text.
 *
 * <p>Models often leave the backticks out, so code that looks like code is picked out as well:
 * calls and signatures such as {@code deposit(long amountCents)}, generic types such as
 * {@code Optional<String>}, method references, file names, and camel-case names such as
 * {@code balanceCents} or {@code IllegalArgumentException}. Skill names from the catalog, such as
 * JavaScript or PostgreSQL, are words, not code, and stay as text.
 */
@Component("codeText")
public class CodeText {

    /** A call or signature, with an optional type or keyword in front, and any calls chained on. */
    private static final String CALL =
            "(?:\\b(?:void|int|long|double|boolean|String|var|record|class|enum|interface|sealed interface|static)\\s+)?"
                    + "\\b[A-Za-z_][\\w.]*(?:<[\\w<>?, ]*>)?\\([^()\\n]{0,80}\\)(?:\\.[A-Za-z_]\\w*(?:\\([^()\\n]{0,80}\\))?)*";
    private static final String GENERIC_TYPE = "\\b[A-Z]\\w*<[\\w<>?, ]+>";
    private static final String METHOD_REFERENCE = "\\b\\w+::\\w+";
    private static final String FILE_NAME = "\\b[\\w-]+\\.(?:java|kt|kts|xml|ya?ml|properties|json|gradle|sql|html|sh)\\b";
    private static final String ANNOTATION = "(?<![\\w@])@[A-Z]\\w+";
    private static final String CAMEL_CASE = "\\b(?:[a-z]+[A-Z]\\w*|[A-Z][a-z0-9]+[A-Z]\\w*)\\b";
    private static final Pattern LOOKS_LIKE_CODE = Pattern.compile(String.join("|",
            CALL, GENERIC_TYPE, METHOD_REFERENCE, FILE_NAME, ANNOTATION, CAMEL_CASE));

    /** Product names written in camel case that are words, not code. */
    private static final Set<String> NOT_CODE = Set.of(
            "GitHub", "GitLab", "IntelliJ", "JetBrains", "YouTube", "LinkedIn", "OpenAI", "macOS", "iOS", "iPhone",
            "PowerShell", "StackOverflow", "DevOps", "TypeScript", "JavaScript", "PostgreSQL", "MySQL", "MongoDB",
            "NoSQL", "GraphQL", "SQLite", "WordPress", "RabbitMQ", "FastAPI", "PyTorch", "TensorFlow", "NumPy");

    private final Set<String> words;

    CodeText(SkillGraph graph) {
        var words = new HashSet<>(NOT_CODE);
        graph.all().forEach(skill -> words.add(skill.name()));
        this.words = Set.copyOf(words);
    }

    /** A fenced block: an optional language name on the opening fence, then the code. */
    private static final Pattern BLOCK = Pattern.compile("```[\\w+#.-]*[ \\t]*\\n?(.*?)(?:\\n?```|\\z)", Pattern.DOTALL);
    private static final Pattern INLINE = Pattern.compile("`([^`\\n]+)`");

    /** What a part of the text is. */
    public enum Kind {
        TEXT,
        CODE,
        BLOCK
    }

    /** One run of text, inline code or a code block. */
    public record Part(Kind kind, String text) {

        public boolean isCode() {
            return kind == Kind.CODE;
        }

        public boolean isBlock() {
            return kind == Kind.BLOCK;
        }

        public boolean isText() {
            return kind == Kind.TEXT;
        }
    }

    /** The parts of {@code text}, in order; empty for {@code null} or blank text. */
    public List<Part> parts(String text) {
        var parts = new ArrayList<Part>();
        if (text == null || text.isBlank()) {
            return parts;
        }
        var blocks = BLOCK.matcher(text);
        int at = 0;
        while (blocks.find()) {
            addInline(text.substring(at, blocks.start()), parts);
            var code = blocks.group(1).stripTrailing();
            if (!code.isBlank()) {
                parts.add(new Part(Kind.BLOCK, code));
            }
            at = blocks.end();
        }
        addInline(text.substring(at), parts);
        return parts;
    }

    private void addInline(String text, List<Part> parts) {
        var inline = INLINE.matcher(text);
        int at = 0;
        while (inline.find()) {
            addText(text.substring(at, inline.start()), parts);
            parts.add(new Part(Kind.CODE, inline.group(1)));
            at = inline.end();
        }
        addText(text.substring(at), parts);
    }

    /** Adds plain text, picking out what looks like code that was left without backticks. */
    private void addText(String text, List<Part> parts) {
        var code = LOOKS_LIKE_CODE.matcher(text);
        int at = 0;
        while (code.find()) {
            var found = code.group();
            if (words.contains(found)) {
                continue;
            }
            addPlain(text.substring(at, code.start()), parts);
            parts.add(new Part(Kind.CODE, found));
            at = code.end();
        }
        addPlain(text.substring(at), parts);
    }

    private static void addPlain(String text, List<Part> parts) {
        if (text.isEmpty()) {
            return;
        }
        // Text next to text, for example around a skill name that was not taken as code, stays one part.
        if (!parts.isEmpty() && parts.getLast().isText()) {
            parts.set(parts.size() - 1, new Part(Kind.TEXT, parts.getLast().text() + text));
        } else {
            parts.add(new Part(Kind.TEXT, text));
        }
    }
}
