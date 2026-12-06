package com.nedkuj.pathwise.agent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Keeps answers the model wrote, so a reload does not pay for the same answer twice. It holds at most
 * {@code capacity} answers and drops the least recently used one first. Requests for the same key at
 * the same moment share one call: the first one asks, the others wait for its answer.
 *
 * <p>Spring's {@code @Cacheable} offers one or the other but not both: {@code sync = true} shares the
 * call, but then it cannot leave out an answer the built-in rules gave, which must not be kept, or the
 * model would never get another chance once it is back.
 *
 * @param <K> what identifies one answer
 * @param <V> the answer
 */
public final class AnswerCache<K, V> {

    private final Map<K, V> kept;
    private final ConcurrentMap<K, CompletableFuture<V>> inFlight = new ConcurrentHashMap<>();

    /** @param capacity the most answers to keep */
    public AnswerCache(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be at least 1, was " + capacity);
        }
        this.kept = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > capacity;
            }
        };
    }

    /**
     * The kept answer for {@code key}, or a new one from {@code compute}, kept only when {@code keep}
     * accepts it. Runs {@code compute} at most once for callers that ask for the same key together.
     */
    public V get(K key, Supplier<V> compute, Predicate<V> keep) {
        var cached = cached(key);
        if (cached.isPresent()) {
            return cached.get();
        }
        var mine = new CompletableFuture<V>();
        var running = inFlight.putIfAbsent(key, mine);
        if (running != null) {
            return await(running);
        }
        try {
            // Another caller may have kept an answer between the first look and taking the key.
            var value = cached(key).orElseGet(compute);
            if (keep.test(value)) {
                put(key, value);
            }
            mine.complete(value);
            return value;
        } catch (RuntimeException | Error e) {
            mine.completeExceptionally(e);
            throw e;
        } finally {
            inFlight.remove(key, mine);
        }
    }

    /** How many answers are kept now. */
    public synchronized int size() {
        return kept.size();
    }

    private synchronized Optional<V> cached(K key) {
        return Optional.ofNullable(kept.get(key));
    }

    private synchronized void put(K key, V value) {
        kept.put(key, value);
    }

    private static <V> V await(CompletableFuture<V> running) {
        try {
            return running.join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof RuntimeException cause) {
                throw cause;
            }
            throw e;
        }
    }
}
