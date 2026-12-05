package com.nedkuj.pathwise.support;

import com.nedkuj.pathwise.gap.HeadStartRule;
import com.nedkuj.pathwise.gap.HeadStartRules;
import com.nedkuj.pathwise.goal.GoalResolver;
import com.nedkuj.pathwise.goal.RoleCatalog;
import com.nedkuj.pathwise.goal.RoleTemplate;
import com.nedkuj.pathwise.skill.SkillCatalogReader;
import com.nedkuj.pathwise.skill.SkillGraph;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** The real catalog files, loaded without a Spring context for fast unit tests. */
public final class TestCatalog {

    public static final JsonMapper JSON = JsonMapper.builder().build();

    public static final SkillGraph GRAPH = new SkillCatalogReader(JSON)
            .read(new ClassPathResource("skills.json"), new ClassPathResource("catalog/skill-catalog.json"));

    public static final RoleCatalog ROLES = readRoles();

    public static final GoalResolver GOALS = new GoalResolver(ROLES, GRAPH);

    public static final HeadStartRules HEAD_STARTS = readHeadStarts();

    public static final int JAVA = 56;
    public static final int SPRING_BOOT = 80;
    public static final int SQL = 92;
    public static final int POSTGRESQL = 14;
    public static final int REST_API = 377;
    public static final int API = 221;
    public static final int GIT = 233;
    public static final int DOCKER = 13;
    public static final int LINUX = 204;
    public static final int KOTLIN = 124;
    public static final int REDIS = 19;
    public static final int CSHARP = 91;
    public static final int MYSQL = 5;

    private TestCatalog() {
    }

    private static RoleCatalog readRoles() {
        try (InputStream in = new ClassPathResource("catalog/role-templates.json").getInputStream()) {
            List<RoleTemplate> templates = JSON.readValue(in, new TypeReference<>() {});
            return new RoleCatalog(templates, GRAPH);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static HeadStartRules readHeadStarts() {
        try (InputStream in = new ClassPathResource("catalog/head-starts.json").getInputStream()) {
            List<HeadStartRule> rules = JSON.readValue(in, new TypeReference<>() {});
            return new HeadStartRules(rules, GRAPH);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
