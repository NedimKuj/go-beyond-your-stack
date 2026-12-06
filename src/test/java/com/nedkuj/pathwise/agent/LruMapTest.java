package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class LruMapTest {

    @Test
    void dropsTheLeastRecentlyUsedEntryWhenFull() {
        var map = new LruMap<String, Integer>(2);
        map.put("a", 1);
        map.put("b", 2);
        map.get("a");

        map.put("c", 3);

        assertThat(map).containsOnlyKeys("a", "c");
    }

    @Test
    void rejectsACapacityBelowOne() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new LruMap<String, Integer>(0))
                .withMessageContaining("at least 1");
    }

    @Test
    void copiesKeepTheCapacity() {
        var map = new LruMap<String, Integer>(1);
        map.put("a", 1);

        var copy = map.clone();
        copy.put("b", 2);

        assertThat(copy).containsOnlyKeys("b");
        assertThat(map).containsOnlyKeys("a");
    }
}
