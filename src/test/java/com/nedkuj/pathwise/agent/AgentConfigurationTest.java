package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.resilience.InvocationRejectedException;

class AgentConfigurationTest {

    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(AgentConfiguration.class);

    @Test
    void geminiIsSetUpWhenItsKeyIsSet() {
        context.withPropertyValues("pathwise.agent.gemini.api-key=test-key")
                .run(app -> assertThat(app).getBean(GeminiModel.class)
                        .satisfies(gemini -> assertThat(gemini.model()).isEqualTo("gemini-3.5-flash-lite")));
    }

    @Test
    void geminiIsLeftOutWhenItsKeyIsBlank() {
        context.withPropertyValues("pathwise.agent.gemini.api-key=")
                .run(app -> assertThat(app).doesNotHaveBean(GeminiModel.class));
    }

    @Test
    void turnsAwayCallsPastTheLimitOnCallsAtOnce() throws Exception {
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var slow = new StubChatModel().answersAfter(started, release, "{}");
        var tier = new ModelTier(AnswerSource.LLM, Provider.ANTHROPIC, "claude-haiku-5-5", ChatClient.create(slow),
                true, null);

        context.withUserConfiguration(ModelCaller.class)
                .withPropertyValues("pathwise.agent.max-concurrent-calls=1")
                .run(app -> {
                    var caller = app.getBean(ModelCaller.class);
                    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                        var first = executor.submit(() -> caller.call(tier, "rules", "input", 100));
                        assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();

                        assertThatExceptionOfType(InvocationRejectedException.class)
                                .isThrownBy(() -> caller.call(tier, "rules", "input", 100));

                        release.countDown();
                        assertThat(first.get(5, TimeUnit.SECONDS).getResult().getOutput().getText()).isEqualTo("{}");
                    }
                });
    }

    @Test
    void theKeyNeverShowsInTheSettings() {
        context.withPropertyValues("pathwise.agent.gemini.api-key=secret-key")
                .run(app -> assertThat(app.getBean(AgentProperties.class).toString()).doesNotContain("secret-key"));
    }
}
