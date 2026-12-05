package com.nedkuj.pathwise.resource;

import static com.nedkuj.pathwise.support.TestCatalog.GRAPH;
import static com.nedkuj.pathwise.support.TestCatalog.JAVA;
import static com.nedkuj.pathwise.support.TestCatalog.JSON;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.core.type.TypeReference;

class ResourceCatalogTest {

    @Test
    void theRealCatalogLoadsAndCoversTheCoreSkills() throws IOException {
        List<ResourceCatalog.Entry> entries;
        try (InputStream in = new ClassPathResource("catalog/resources.json").getInputStream()) {
            entries = JSON.readValue(in, new TypeReference<>() {});
        }
        var catalog = new ResourceCatalog(entries, GRAPH);

        assertThat(entries).hasSizeGreaterThanOrEqualTo(60);
        assertThat(catalog.forSkill(JAVA)).isNotEmpty()
                .allSatisfy(resource -> assertThat(resource.url().getScheme()).isEqualTo("https"));
        assertThat(catalog.about(JAVA)).hasValueSatisfying(found -> assertThat(found.skill().name()).isEqualTo("Java"));
    }

    @Test
    void skillsWithoutResourcesGetAnEmptyListAndUnknownSkillsNothing() {
        var catalog = new ResourceCatalog(List.of(), GRAPH);

        assertThat(catalog.forSkill(JAVA)).isEmpty();
        assertThat(catalog.about(9999)).isEmpty();
    }

    @Test
    void plainHttpLinksAreRejected() {
        var insecure = new LearningResource("Old site", "Someone", URI.create("http://example.com/"), ResourceKind.DOCS, true);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ResourceCatalog(List.of(new ResourceCatalog.Entry(JAVA, List.of(insecure))), GRAPH));
    }

    @Test
    void hostDropsTheWwwPrefix() {
        var resource = new LearningResource("PHP", "PHP", URI.create("https://www.php.net/manual/en/"), ResourceKind.DOCS, true);

        assertThat(resource.host()).isEqualTo("php.net");
    }
}
