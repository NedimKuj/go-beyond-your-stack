package com.nedkuj.pathwise.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.ui.CodeText.Kind;
import com.nedkuj.pathwise.ui.CodeText.Part;
import com.nedkuj.pathwise.support.TestCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class CodeTextTest {

    private final CodeText codeText = new CodeText(TestCatalog.GRAPH);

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
    void markupIsKeptAsCharactersForTheTemplateToEscape() {
        assertThat(codeText.parts("<script>alert(1)</script> and `<b>`"))
                .containsExactly(
                        new Part(Kind.TEXT, "<script>"),
                        new Part(Kind.CODE, "alert(1)"),
                        new Part(Kind.TEXT, "</script> and "),
                        new Part(Kind.CODE, "<b>"));
    }

    @Test
    void picksOutCodeLeftWithoutBackticks() {
        assertThat(code("Add void deposit(long amountCents) that throws IllegalArgumentException, and a private long balanceCents field."))
                .containsExactly("void deposit(long amountCents)", "IllegalArgumentException", "balanceCents");
        assertThat(code("Add Optional<String> lastError() to practise Optional as a return type."))
                .containsExactly("Optional<String>", "lastError()");
        assertThat(code("Create BankAccount.java, then use List.of(100, 250).stream().mapToLong(Long::longValue).sum()."))
                .containsExactly("BankAccount.java", "List.of(100, 250).stream().mapToLong(Long::longValue).sum()");
        assertThat(code("Model it as a sealed interface TxResult permitting record Ok(long balanceCents), with @Override."))
                .containsExactly("TxResult", "record Ok(long balanceCents)", "@Override");
    }

    @Test
    void leavesProseAndSkillNamesAsText() {
        assertThat(code("Coming from Kotlin (advanced), JavaScript and PostgreSQL carry over; GitHub Actions too."))
                .isEmpty();
        assertThat(codeText.parts("Learn TypeScript after JavaScript.")).hasSize(1);
    }

    @Test
    void blankTextHasNoParts() {
        assertThat(codeText.parts(null)).isEmpty();
        assertThat(codeText.parts("  ")).isEmpty();
    }

    private List<String> code(String text) {
        return codeText.parts(text).stream().filter(Part::isCode).map(Part::text).toList();
    }
}
