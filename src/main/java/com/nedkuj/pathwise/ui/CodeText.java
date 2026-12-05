package com.nedkuj.pathwise.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Splits AI coach text into plain text and code, so templates can show code in a code font without
 * ever rendering the text as HTML. Code is marked the way the coach is asked to write it: a
 * {@code `name`} in backticks inline, or a block fenced with three backticks. A block left open,
 * for example by the length cap, runs to the end of the text; a lone backtick stays as text.
 */
@Component("codeText")
public class CodeText {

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

    private static void addInline(String text, List<Part> parts) {
        var inline = INLINE.matcher(text);
        int at = 0;
        while (inline.find()) {
            addText(text.substring(at, inline.start()), parts);
            parts.add(new Part(Kind.CODE, inline.group(1)));
            at = inline.end();
        }
        addText(text.substring(at), parts);
    }

    private static void addText(String text, List<Part> parts) {
        if (!text.isEmpty()) {
            parts.add(new Part(Kind.TEXT, text));
        }
    }
}
