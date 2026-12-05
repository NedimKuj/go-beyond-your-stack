package com.nedkuj.pathwise.config;

import com.nedkuj.pathwise.skill.SkillCatalogReader;
import com.nedkuj.pathwise.skill.SkillGraph;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PathwiseProperties.class)
class CatalogConfiguration {

    @Bean
    SkillGraph skillGraph(JsonMapper jsonMapper, PathwiseProperties properties) {
        return new SkillCatalogReader(jsonMapper).read(properties.skillGraph(), properties.skillCatalog());
    }
}
