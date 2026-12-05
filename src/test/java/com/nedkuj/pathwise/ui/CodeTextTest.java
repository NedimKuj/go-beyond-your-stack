package com.nedkuj.pathwise.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.ui.CodeText.Kind;
import com.nedkuj.pathwise.ui.CodeText.Part;
import org.junit.jupiter.api.Test;

class CodeTextTest {

    private final CodeText codeText = new CodeText();

    @Test
    void marksInlineCodeInBackticks() {
        assertThat(codeText.parts("Use a `record` instead of a `data class`."))
                .containsExactly(
                        new Part(Kind.TEXT, "Use a "),
                        new Part(Kind.CODE, "record"),
                        new Part(Kind.TEXT, " instead of a "),
                        new Part(Kind.CODE, "data class"),
                        new Part(Kind.TEXT, "."));
    }

    @Test
    void takesAFencedBlockWithoutItsLanguageName() {
        assertThat(codeText.parts("For example:\n```java\nrecord Money(long cents) {}\n```\nThat is all."))
                .containsExactly(
                        new Part(Kind.TEXT, "For example:\n"),
                        new Part(Kind.BLOCK, "record Money(long cents) {}"),
                        new Part(Kind.TEXT, "\nThat is all."));
    }

    @Test
    void aBlockCutOffByTheLengthCapRunsToTheEnd() {
        assertThat(codeText.parts("Like this:\n```java\nvar x = 1;\nvar y…"))
                .containsExactly(new Part(Kind.TEXT, "Like this:\n"), new Part(Kind.BLOCK, "var x = 1;\nvar y…"));
    }

    @Test
    void aLoneBacktickStaysText() {
        assertThat(codeText.parts("Kotlin's ` is not Java's")).containsExactly(new Part(Kind.TEXT, "Kotlin's ` is not Java's"));
    }

    @Test
    void markupStaysPlainText() {
        assertThat(codeText.parts("<script>alert(1)</script> and `<b>`"))
                .containsExactly(
                        new Part(Kind.TEXT, "<script>alert(1)</script> and "),
                        new Part(Kind.CODE, "<b>"));
    }

    @Test
    void blankTextHasNoParts() {
        assertThat(codeText.parts(null)).isEmpty();
        assertThat(codeText.parts("  ")).isEmpty();
    }
}
