package com.nedkuj.pathwise.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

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
    void theKeyNeverShowsInTheSettings() {
        context.withPropertyValues("pathwise.agent.gemini.api-key=secret-key")
                .run(app -> assertThat(app.getBean(AgentProperties.class).toString()).doesNotContain("secret-key"));
    }
}
