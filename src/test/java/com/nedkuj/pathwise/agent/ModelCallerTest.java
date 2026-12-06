package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.core.http.Headers;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ModelCallerTest {

    @ParameterizedTest
    @CsvSource({"408, true", "409, true", "429, true", "500, true", "529, true", "400, false", "401, false", "404, false"})
    void retriesOnlyWhatCanPass(int status, boolean retryable) {
        assertThat(ModelCaller.isRetryable(status)).isEqualTo(retryable);
    }

    @Test
    void readsTheWaitFromTheRetryAfterHeader() {
        assertThat(ModelCaller.retryAfter(headers("retry-after", " 7 "))).contains(Duration.ofSeconds(7));
    }

    @Test
    void capsAnAbsurdWaitAtAnHour() {
        assertThat(ModelCaller.retryAfter(headers("retry-after", "999999"))).contains(Duration.ofHours(1));
    }

    @Test
    void ignoresAWaitItCannotRead() {
        assertThat(ModelCaller.retryAfter(headers("retry-after", "Wed, 21 Oct 2026 07:28:00 GMT"))).isEmpty();
        assertThat(ModelCaller.retryAfter(Headers.builder().build())).isEmpty();
    }

    @Test
    void anAnthropicRateLimitSaysHowLongToWait() {
        var translated = ModelCaller.translate(ProviderErrors.rateLimited(3));

        assertThat(translated).isInstanceOfSatisfying(LlmCallException.class, call -> {
            assertThat(call.retryable()).isTrue();
            assertThat(call.rateLimited()).isTrue();
            assertThat(call.retryAfter()).contains(Duration.ofSeconds(3));
            assertThat(call).hasMessageContaining("429");
        });
    }

    @Test
    void aRejectedKeyIsNotWorthRetrying() {
        assertThat(ModelCaller.translate(ProviderErrors.unauthorized())).isInstanceOfSatisfying(LlmCallException.class,
                call -> assertThat(call.retryable()).isFalse());
    }

    @Test
    void anErrorNoProviderSentIsPassedOnAsItIs() {
        var error = new IllegalStateException("boom");

        assertThat(ModelCaller.translate(error)).isSameAs(error);
    }

    private static Headers headers(String name, String value) {
        return Headers.builder().put(name, value).build();
    }
}
