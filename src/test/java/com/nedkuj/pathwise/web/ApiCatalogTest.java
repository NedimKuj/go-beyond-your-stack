package com.nedkuj.pathwise.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest
@AutoConfigureMockMvc
class ApiCatalogTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void describesOnlyTheJsonApiInTagOrder() {
        var docs = assertThat(mvc.get().uri("/v3/api-docs")).hasStatusOk().bodyJson();

        docs.extractingPath("$.info.title").isEqualTo("Pathwise API");
        docs.extractingPath("$.tags[*].name").asArray().containsExactly(
                ApiDocs.PROFILES, ApiDocs.SKILL_GRAPH, ApiDocs.GAPS, ApiDocs.LEARNING_PATH,
                ApiDocs.RESOURCES, ApiDocs.DAILY, ApiDocs.COACH, ApiDocs.COACH_HEALTH);
        docs.extractingPath("$.paths").asMap()
                .isNotEmpty()
                .allSatisfy((path, item) -> assertThat(path).startsWith("/api/"));
    }

    @Test
    void explainsEachEndpointWithItsSuccessAndErrorBodies() {
        var docs = assertThat(mvc.get().uri("/v3/api-docs")).hasStatusOk().bodyJson();
        var path = "$.paths['/api/profiles/{profileId}/path'].get";

        docs.extractingPath(path + ".summary").isEqualTo("Get the learning path");
        docs.extractingPath(path + ".tags").asArray().containsExactly(ApiDocs.LEARNING_PATH);
        docs.extractingPath(path + ".responses.200.content['application/json'].schema.$ref")
                .isEqualTo("#/components/schemas/LearningPath");
        docs.extractingPath(path + ".responses.404.content['application/problem+json'].schema.$ref")
                .isEqualTo("#/components/schemas/ProblemDetail");
    }

    @Test
    void servesTheCatalogPageWithTheAppsLayout() {
        assertThat(mvc.get().uri("/api").accept(MediaType.TEXT_HTML))
                .hasStatusOk()
                .bodyText()
                .contains("The Pathwise", "id=\"swagger-ui\"", "data-spec=\"/v3/api-docs\"", "AI coach health");
    }
}
