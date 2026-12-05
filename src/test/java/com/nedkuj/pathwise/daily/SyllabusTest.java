package com.nedkuj.pathwise.daily;

import static org.assertj.core.api.Assertions.assertThat;

import com.nedkuj.pathwise.resource.Lesson;
import com.nedkuj.pathwise.resource.LessonKind;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;

class SyllabusTest {

    private static final List<Lesson> PLAN = List.of(
            lesson("Hello world", 20, LessonKind.LESSON, true),
            lesson("Classes", 50, LessonKind.LESSON, false),
            lesson("Build a CLI", 0, LessonKind.PROJECT, false),
            lesson("Build a web app", 0, LessonKind.PROJECT, false));

    @Test
    void lessonsTakeAsManySessionsAsTheirMinutesNeed() {
        var syllabus = Syllabus.of(PLAN, false, 25);

        assertThat(syllabus.at(1, 10)).satisfies(bite -> {
            assertThat(bite.title()).isEqualTo("Hello world");
            assertThat(bite.parts()).isEqualTo(1);
        });
        assertThat(syllabus.at(3, 10)).satisfies(bite -> {
            assertThat(bite.title()).isEqualTo("Classes");
            assertThat(bite.number()).isEqualTo(2);
            assertThat(bite.of()).isEqualTo(4);
            assertThat(bite.part()).isEqualTo(2);
            assertThat(bite.parts()).isEqualTo(2);
            assertThat(bite.source()).isEqualTo("example.com");
        });
    }

    @Test
    void projectsShareTheSessionsTheEstimateHasLeft() {
        var syllabus = Syllabus.of(PLAN, false, 25);

        // 3 lesson sessions, then 7 project sessions split 4 and 3
        assertThat(syllabus.sessions(10)).isEqualTo(10);
        assertThat(syllabus.at(7, 10)).extracting(BiteActivity::title, BiteActivity::part, BiteActivity::parts)
                .containsExactly("Build a CLI", 4, 4);
        assertThat(syllabus.at(8, 10)).extracting(BiteActivity::title, BiteActivity::part, BiteActivity::parts)
                .containsExactly("Build a web app", 1, 3);
    }

    @Test
    void theLessonsCanOutlastAShortEstimate() {
        assertThat(Syllabus.of(PLAN, false, 25).sessions(2)).isEqualTo(5);
    }

    @Test
    void aHeadStartSkipsTheBasics() {
        var syllabus = Syllabus.of(PLAN, true, 25);

        assertThat(syllabus.at(1, 10).title()).isEqualTo("Classes");
        assertThat(syllabus.at(1, 10).of()).isEqualTo(3);
    }

    private static Lesson lesson(String title, int minutes, LessonKind kind, boolean basics) {
        return new Lesson(title, URI.create("https://www.example.com/" + minutes), minutes, "Do it.", kind, basics);
    }
}
