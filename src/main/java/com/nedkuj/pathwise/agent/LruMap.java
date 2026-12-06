package com.nedkuj.pathwise.agent;

import java.io.Serial;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A map that keeps at most {@code capacity} entries and drops the least recently used one to make
 * room. Not thread-safe: callers guard it themselves.
 */
public final class LruMap<K, V> extends LinkedHashMap<K, V> {

    @Serial
    private static final long serialVersionUID = 1L;

    private final int capacity;

    /** @param capacity the most entries to keep */
    public LruMap(int capacity) {
        super(16, 0.75f, true);
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be at least 1, was " + capacity);
        }
        this.capacity = capacity;
    }

    @Override
    protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
        return size() > capacity;
    }

    /** A copy with the same entries, order and capacity. */
    @Override
    @SuppressWarnings("unchecked")
    public LruMap<K, V> clone() {
        return (LruMap<K, V>) super.clone();
    }
}
