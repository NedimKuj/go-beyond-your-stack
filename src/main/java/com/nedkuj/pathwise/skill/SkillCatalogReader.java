package com.nedkuj.pathwise.skill;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.core.io.Resource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Builds the {@link SkillGraph} from the kit's {@code skills.json} (ids, names, categories) and our
 * own catalog (base hours and prerequisites).
 */
public class SkillCatalogReader {

    private final JsonMapper jsonMapper;

    public SkillCatalogReader(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public SkillGraph read(Resource skillsJson, Resource catalogJson) {
        List<TaxonomyNode> taxonomy = readJson(skillsJson, new TypeReference<>() {});
        CatalogFile catalog = readJson(catalogJson, new TypeReference<>() {});

        Map<Integer, CatalogEntry> entries = catalog.skills().stream()
                .collect(Collectors.toMap(CatalogEntry::id, Function.identity()));
        var unknown = entries.keySet().stream()
                .filter(id -> taxonomy.stream().noneMatch(node -> node.id() == id))
                .toList();
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException("Catalog lists skills missing from the graph: " + unknown);
        }

        var skills = taxonomy.stream()
                .map(node -> {
                    var entry = entries.get(node.id());
                    return entry == null
                            ? new Skill(node.id(), node.name(), node.parentId(), catalog.defaultHours(), List.of())
                            : new Skill(node.id(), node.name(), node.parentId(), entry.hours(), entry.prerequisites());
                })
                .toList();
        return new SkillGraph(skills);
    }

    private <T> T readJson(Resource resource, TypeReference<T> type) {
        try (InputStream in = resource.getInputStream()) {
            return jsonMapper.readValue(in, type);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + resource.getDescription(), e);
        }
    }

    private record TaxonomyNode(int id, String name, @JsonProperty("parent_id") Integer parentId) {
    }

    private record CatalogFile(int defaultHours, List<CatalogEntry> skills) {
    }

    private record CatalogEntry(int id, int hours, List<Integer> prerequisites) {
    }
}
