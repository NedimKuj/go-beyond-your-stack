package com.nedkuj.pathwise.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.expression.ThymeleafEvaluationContext;

@SpringBootTest
class CodeTextFragmentTest {

    @Autowired
    private SpringTemplateEngine templates;

    @Autowired
    private ApplicationContext context;

    @Test
    void showsCodeAsCodeAndEscapesEverythingElse() {
        var html = render("Use `Optional<String>` <b>here</b>:\n```java\nif (a < b) {}\n```");

        assertThat(html)
                .contains("<code class=\"code-inline\">Optional&lt;String&gt;</code>")
                .contains("&lt;b&gt;here&lt;/b&gt;")
                .contains("<pre class=\"code-block\"><code>if (a &lt; b) {}</code></pre>")
                .doesNotContain("<b>here");
    }

    private String render(String text) {
        var variables = new Context();
        variables.setVariable(ThymeleafEvaluationContext.THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME,
                new ThymeleafEvaluationContext(context, null));
        variables.setVariable("t", text);
        return templates.process("fragments/agent", Set.of("text(t)"), variables);
    }
}
