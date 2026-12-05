package com.nedkuj.pathwise.profile;

import com.nedkuj.pathwise.goal.Requirement;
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
@RequestMapping("/api/profiles")
class ProfileController {

    private final ProfileService profiles;

    ProfileController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @PostMapping
    ResponseEntity<Profile> create(@Valid @RequestBody ProfileRequest request) {
        var profile = profiles.create(request);
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(profile.id())
                .toUri();
        return ResponseEntity.created(location).body(profile);
    }

    @GetMapping
    List<Profile> list() {
        return profiles.list();
    }

    @GetMapping("/{id}")
    Profile get(@PathVariable UUID id) {
        return profiles.get(id);
    }

    @PutMapping("/{id}")
    Profile replace(@PathVariable UUID id, @Valid @RequestBody ProfileRequest request) {
        return profiles.replace(id, request);
    }

    @PutMapping("/{id}/goal/skills/{skillId}")
    Profile addGoalSkill(
            @PathVariable UUID id, @PathVariable int skillId, @Valid @RequestBody GoalSkillRequest request) {
        return profiles.addGoalSkill(id, new Requirement(skillId, request.level()));
    }

    @DeleteMapping("/{id}/goal/skills/{skillId}")
    Profile removeGoalSkill(@PathVariable UUID id, @PathVariable int skillId) {
        return profiles.removeGoalSkill(id, skillId);
    }

    /** Takes back the removal of a skill that came with the goal. */
    @PostMapping("/{id}/goal/skills/{skillId}/restore")
    Profile restoreGoalSkill(@PathVariable UUID id, @PathVariable int skillId) {
        return profiles.restoreGoalSkill(id, skillId);
    }
}
