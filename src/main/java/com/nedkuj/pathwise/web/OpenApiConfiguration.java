package com.nedkuj.pathwise.web;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.tags.Tag;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ProblemDetail;

/**
 * The title, summary and tag order of the OpenAPI description that springdoc builds from the
 * controllers. The API catalog page at {@code /api} renders it.
 *
 * <p>Controllers document their own error codes with {@code @ApiResponse}; {@link #problemDetailErrors()}
 * gives every one of them the RFC 9457 body that {@link ApiExceptionHandler} actually sends.
 */
@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

    @Bean
    OpenAPI pathwiseOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Pathwise API")
                        .version("1.0")
                        .description("""
                                Everything the web app does, as JSON. Create a profile with what you know and \
                                where you want to go, then read its gaps, its learning path and today's bite. \
                                Errors come back as RFC 9457 problem details. Every AI coach answer carries a \
                                `provenance` that says whether the AI coach or the built-in rules answered."""))
                .tags(List.of(
                        tag(ApiDocs.PROFILES,
                                "Who is learning: known skills, experience, the goal and the weekly time budget."),
                        tag(ApiDocs.SKILL_GRAPH,
                                "The 100-skill graph with prerequisites, and the role templates a goal can point at."),
                        tag(ApiDocs.GAPS,
                                "What stands between a profile and its goal, and the head starts it already has."),
                        tag(ApiDocs.LEARNING_PATH,
                                "The gaps in prerequisite order with hour estimates, progress, and step changes."),
                        tag(ApiDocs.RESOURCES,
                                "Curated courses, docs and books for a skill or for every step still ahead."),
                        tag(ApiDocs.DAILY,
                                "A daily time budget and the bite of the current step that fits into it."),
                        tag(ApiDocs.COACH,
                                "Answers in plain words, with the built-in rules as a fallback when the AI is down."),
                        tag(ApiDocs.COACH_HEALTH,
                                "Which tier answered, each tier's breaker and latency, and the latest answers.")));
    }

    @Bean
    OpenApiCustomizer problemDetailErrors() {
        return openApi -> {
            ModelConverters.getInstance().read(ProblemDetail.class).forEach(openApi.getComponents()::addSchemas);
            var problem = new Content().addMediaType(
                    org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/ProblemDetail")));
            openApi.getPaths().values().stream()
                    .map(PathItem::readOperations)
                    .flatMap(List::stream)
                    .flatMap(operation -> operation.getResponses().entrySet().stream())
                    .filter(response -> response.getKey().startsWith("4"))
                    .forEach(response -> response.getValue().setContent(problem));
        };
    }

    private static Tag tag(String name, String description) {
        return new Tag().name(name).description(description);
    }
}
