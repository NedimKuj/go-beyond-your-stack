package com.nedkuj.pathwise.resource;

import static com.nedkuj.pathwise.support.TestCatalog.GRAPH;
import static com.nedkuj.pathwise.support.TestCatalog.JAVA;
import static com.nedkuj.pathwise.support.TestCatalog.JSON;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.core.type.TypeReference;

class LessonPlansTest {

    @Test
    void theRealPlansLoadAndEndWithAProject() throws IOException {
        List<LessonPlans.Entry> entries;
        try (InputStream in = new ClassPathResource("catalog/lessons.json").getInputStream()) {
            entries = JSON.readValue(in, new TypeReference<>() {});
        }
        var plans = new LessonPlans(entries, GRAPH);

        assertThat(entries).hasSizeGreaterThanOrEqualTo(17);
        assertThat(plans.forSkill(JAVA)).first()
                .satisfies(lesson -> assertThat(lesson.url()).hasToString("https://dev.java/learn/first-steps/"));
        assertThat(plans.forSkill(JAVA)).last().extracting(Lesson::kind).isEqualTo(LessonKind.PROJECT);
        assertThat(plans.forSkill(9999)).isEmpty();
    }

    @Test
    void aPlanWithoutAProjectIsRejected() {
        var lesson = lesson("Classes", "https://dev.java/learn/language/oop/", LessonKind.LESSON, 30);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LessonPlans(List.of(new LessonPlans.Entry(JAVA, List.of(lesson))), GRAPH))
                .withMessageContaining("needs a project");
    }

    @Test
    void lessonsNeedHttpsLinksAndMinutes() {
        var project = lesson("Build it", "https://dev.java/learn/", LessonKind.PROJECT, 0);
        var insecure = lesson("Old", "http://example.com/", LessonKind.LESSON, 20);
        var timeless = lesson("Classes", "https://dev.java/learn/language/oop/", LessonKind.LESSON, 0);

        assertThatIllegalArgumentException().isThrownBy(
                () -> new LessonPlans(List.of(new LessonPlans.Entry(JAVA, List.of(insecure, project))), GRAPH));
        assertThatIllegalArgumentException().isThrownBy(
                () -> new LessonPlans(List.of(new LessonPlans.Entry(JAVA, List.of(timeless, project))), GRAPH));
    }

    private static Lesson lesson(String title, String url, LessonKind kind, int minutes) {
        return new Lesson(title, URI.create(url), minutes, "Do the exercise.", kind, false);
    }
}
