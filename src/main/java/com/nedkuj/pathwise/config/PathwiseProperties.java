package com.nedkuj.pathwise.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.core.io.Resource;
import org.springframework.validation.annotation.Validated;

/**
 * Settings under {@code pathwise.*}.
 *
 * @param skillGraph the kit's skill taxonomy
 * @param skillCatalog our hours and prerequisites per skill
 * @param roleTemplates goal templates that map a role to required skills
 * @param headStarts rules for skills that are quicker to learn when you know a related one
 * @param resources where to learn each skill
 * @param lessons ordered chapters and projects per skill, for the daily bites
 * @param defaultHoursPerWeek time budget used when a profile does not set one
 */
@Validated
@ConfigurationProperties("pathwise")
public record PathwiseProperties(
        @NotNull Resource skillGraph,
        @NotNull Resource skillCatalog,
        @NotNull Resource roleTemplates,
        @NotNull Resource headStarts,
        @NotNull Resource resources,
        @NotNull Resource lessons,
        @DefaultValue("8") @Min(1) @Max(80) int defaultHoursPerWeek) {
}
