package com.nedkuj.pathwise.skill;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LevelTest {

    @ParameterizedTest
    @CsvSource({
        "NONE, BEGINNER, 1",
        "NONE, ADVANCED, 6",
        "BEGINNER, INTERMEDIATE, 2",
        "ADVANCED, INTERMEDIATE, 0"
    })
    void effortGrowsWithEachLevel(Level from, Level to, int units) {
        assertThat(from.effortUnitsTo(to)).isEqualTo(units);
    }

    @Test
    void advancedWorkNeedsIntermediatePrerequisites() {
        assertThat(Level.INTERMEDIATE.prerequisiteLevel()).isEqualTo(Level.BEGINNER);
        assertThat(Level.ADVANCED.prerequisiteLevel()).isEqualTo(Level.INTERMEDIATE);
    }
}
