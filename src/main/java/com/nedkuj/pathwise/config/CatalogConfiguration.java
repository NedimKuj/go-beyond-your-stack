package com.nedkuj.pathwise.config;

import com.nedkuj.pathwise.gap.HeadStartRule;
import com.nedkuj.pathwise.gap.HeadStartRules;
import com.nedkuj.pathwise.goal.RoleCatalog;
import com.nedkuj.pathwise.goal.RoleTemplate;
import com.nedkuj.pathwise.resource.LessonPlans;
import com.nedkuj.pathwise.resource.ResourceCatalog;
import com.nedkuj.pathwise.skill.SkillCatalogReader;
import com.nedkuj.pathwise.skill.SkillGraph;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PathwiseProperties.class)
class CatalogConfiguration {

    @Bean
    SkillGraph skillGraph(JsonMapper jsonMapper, PathwiseProperties properties) {
        return new SkillCatalogReader(jsonMapper).read(properties.skillGraph(), properties.skillCatalog());
    }

    @Bean
    RoleCatalog roleCatalog(JsonMapper jsonMapper, PathwiseProperties properties, SkillGraph graph) {
        try (InputStream in = properties.roleTemplates().getInputStream()) {
            List<RoleTemplate> templates = jsonMapper.readValue(in, new TypeReference<>() {});
            return new RoleCatalog(templates, graph);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read role templates", e);
        }
    }

    @Bean
    HeadStartRules headStartRules(JsonMapper jsonMapper, PathwiseProperties properties, SkillGraph graph) {
        try (InputStream in = properties.headStarts().getInputStream()) {
            List<HeadStartRule> rules = jsonMapper.readValue(in, new TypeReference<>() {});
            return new HeadStartRules(rules, graph);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read head starts", e);
        }
    }

    @Bean
    ResourceCatalog resourceCatalog(JsonMapper jsonMapper, PathwiseProperties properties, SkillGraph graph) {
        try (InputStream in = properties.resources().getInputStream()) {
            List<ResourceCatalog.Entry> entries = jsonMapper.readValue(in, new TypeReference<>() {});
            return new ResourceCatalog(entries, graph);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read learning resources", e);
        }
    }

    @Bean
    LessonPlans lessonPlans(JsonMapper jsonMapper, PathwiseProperties properties, SkillGraph graph) {
        try (InputStream in = properties.lessons().getInputStream()) {
            List<LessonPlans.Entry> entries = jsonMapper.readValue(in, new TypeReference<>() {});
            return new LessonPlans(entries, graph);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read lesson plans", e);
        }
    }
}
