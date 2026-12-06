package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class AnswerCacheTest {

    private final AnswerCache<String, String> cache = new AnswerCache<>(2);
    private final AtomicInteger calls = new AtomicInteger();

    @Test
    void keepsAnAnswerTheModelWrote() {
        assertThat(cache.get("a", () -> answer("model"), value -> true)).isEqualTo("model 1");
        assertThat(cache.get("a", () -> answer("model"), value -> true)).isEqualTo("model 1");

        assertThat(calls).hasValue(1);
    }

    @Test
    void asksAgainWhenTheAnswerWasNotWorthKeeping() {
        cache.get("a", () -> answer("rules"), value -> false);
        var second = cache.get("a", () -> answer("model"), value -> true);

        assertThat(second).isEqualTo("model 2");
        assertThat(cache.size()).isEqualTo(1);
    }

    @Test
    void dropsTheLeastRecentlyUsedAnswerWhenFull() {
        cache.get("a", () -> answer("a"), value -> true);
        cache.get("b", () -> answer("b"), value -> true);
        cache.get("a", () -> answer("a"), value -> true);
        cache.get("c", () -> answer("c"), value -> true);

        assertThat(cache.size()).isEqualTo(2);
        assertThat(cache.get("a", () -> answer("a again"), value -> true)).isEqualTo("a 1");
        assertThat(cache.get("b", () -> answer("b again"), value -> true)).isEqualTo("b again 4");
    }

    @Test
    void callersAskingTogetherShareOneCall() throws Exception {
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> cache.get("a", () -> {
                started.countDown();
                await(release);
                return answer("shared");
            }, value -> true));
            started.await(5, TimeUnit.SECONDS);
            var second = executor.submit(() -> cache.get("a", () -> answer("own"), value -> true));
            Thread.sleep(50);
            release.countDown();

            assertThat(first.get(5, TimeUnit.SECONDS)).isEqualTo("shared 1");
            assertThat(second.get(5, TimeUnit.SECONDS)).isEqualTo("shared 1");
        }
        assertThat(calls).hasValue(1);
    }

    @Test
    void passesAFailureOnAndKeepsNothing() {
        assertThatIllegalStateException()
                .isThrownBy(() -> cache.get("a", () -> {
                    throw new IllegalStateException("boom");
                }, value -> true));

        assertThat(cache.size()).isZero();
        assertThat(cache.get("a", () -> answer("after"), value -> true)).isEqualTo("after 1");
    }

    @Test
    void refusesAnEmptyCapacity() {
        assertThatIllegalArgumentException().isThrownBy(() -> new AnswerCache<String, String>(0));
    }

    private String answer(String text) {
        return text + " " + calls.incrementAndGet();
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
