package com.nedkuj.pathwise.skill;

import static com.nedkuj.pathwise.support.TestCatalog.GRAPH;
import static com.nedkuj.pathwise.support.TestCatalog.JAVA;
import static com.nedkuj.pathwise.support.TestCatalog.SPRING_BOOT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class SkillGraphTest {

    @Test
    void loadsEverySkillFromTheKitWithOurCatalogLayeredOn() {
        assertThat(GRAPH.all()).hasSize(100);
        assertThat(GRAPH.get(SPRING_BOOT))
                .returns("Spring Boot", Skill::name)
                .returns(JAVA, Skill::parentId)
                .returns(20, Skill::baseHours)
                .returns(List.of(JAVA), Skill::prerequisiteIds);
    }

    @Test
    void rootSkillsHaveNoParent() {
        assertThat(GRAPH.get(JAVA).parentId()).isNull();
    }

    @Test
    void unknownSkillIsReported() {
        assertThat(GRAPH.find(999_999)).isEmpty();
        assertThatThrownBy(() -> GRAPH.get(999_999))
                .isInstanceOf(UnknownSkillException.class)
                .hasMessageContaining("999999");
        assertThatThrownBy(() -> GRAPH.requireKnown(999_999)).isInstanceOf(UnknownSkillException.class);
    }

    @Test
    void knownSkillPassesTheCheck() {
        assertThatCode(() -> GRAPH.requireKnown(SPRING_BOOT)).doesNotThrowAnyException();
    }

    @Test
    void rejectsPrerequisiteCycles() {
        var a = new Skill(1, "A", null, 5, List.of(2));
        var b = new Skill(2, "B", null, 5, List.of(3));
        var c = new Skill(3, "C", null, 5, List.of(1));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SkillGraph(List.of(a, b, c)))
                .withMessageContaining("cycle");
    }

    @Test
    void rejectsUnknownPrerequisites() {
        var a = new Skill(1, "A", null, 5, List.of(42));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SkillGraph(List.of(a)))
                .withMessageContaining("unknown prerequisite 42");
    }
}
