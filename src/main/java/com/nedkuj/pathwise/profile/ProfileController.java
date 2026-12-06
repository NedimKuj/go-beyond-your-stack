package com.nedkuj.pathwise.profile;

import com.nedkuj.pathwise.goal.Requirement;
import com.nedkuj.pathwise.web.ApiDocs;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@Tag(name = ApiDocs.PROFILES)
@RequestMapping("/api/profiles")
class ProfileController {

    private final ProfileService profiles;

    ProfileController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @Operation(
            summary = "Create a profile",
            description = "Returns the new profile with its id and a Location header. The goal is a role "
                    + "template, a stack of skills or a project.")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "400", description = "The body failed validation, or names an unknown skill or role")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            content = @Content(
                    examples = @ExampleObject(name = "Kotlin to Java backend", value = ApiDocs.SAMPLE_PROFILE)))
    @PostMapping
    ResponseEntity<Profile> create(@Valid @RequestBody ProfileRequest request) {
        var profile = profiles.create(request);
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(profile.id())
                .toUri();
        return ResponseEntity.created(location).body(profile);
    }

    @Operation(summary = "List all profiles")
    @GetMapping
    List<Profile> list() {
        return profiles.list();
    }

    @Operation(summary = "Get a profile")
    @ApiResponse(responseCode = "200", description = "The profile", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @GetMapping("/{id}")
    Profile get(@PathVariable UUID id) {
        return profiles.get(id);
    }

    @Operation(
            summary = "Replace a profile",
            description = "Replaces skills, goal and time budget at once; the learning path replans from "
                    + "it.")
    @ApiResponse(responseCode = "200", description = "The updated profile", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @ApiResponse(responseCode = "400", description = "The body failed validation")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            content = @Content(
                    examples = @ExampleObject(name = "Kotlin to Java backend", value = ApiDocs.SAMPLE_PROFILE)))
    @PutMapping("/{id}")
    Profile replace(@PathVariable UUID id, @Valid @RequestBody ProfileRequest request) {
        return profiles.replace(id, request);
    }

    @Operation(
            summary = "Add a skill to the goal",
            description = "Adds a skill the goal did not ask for, at the given level, or changes its level.")
    @ApiResponse(responseCode = "200", description = "The profile with its new goal", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @PutMapping("/{id}/goal/skills/{skillId}")
    Profile addGoalSkill(
            @PathVariable UUID id, @PathVariable int skillId, @Valid @RequestBody GoalSkillRequest request) {
        return profiles.addGoalSkill(id, new Requirement(skillId, request.level()));
    }

    @Operation(
            summary = "Remove a skill from the goal",
            description = "Takes a skill out of the goal; restore brings back one that came with a role "
                    + "template.")
    @ApiResponse(responseCode = "200", description = "The profile with its new goal", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @DeleteMapping("/{id}/goal/skills/{skillId}")
    Profile removeGoalSkill(@PathVariable UUID id, @PathVariable int skillId) {
        return profiles.removeGoalSkill(id, skillId);
    }

    /** Takes back the removal of a skill that came with the goal. */
    @Operation(summary = "Restore a removed goal skill")
    @ApiResponse(responseCode = "200", description = "The profile with its new goal", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @PostMapping("/{id}/goal/skills/{skillId}/restore")
    Profile restoreGoalSkill(@PathVariable UUID id, @PathVariable int skillId) {
        return profiles.restoreGoalSkill(id, skillId);
    }
}
