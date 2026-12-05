package com.nedkuj.pathwise.ui;

import com.nedkuj.pathwise.config.PathwiseProperties;
import com.nedkuj.pathwise.goal.RoleCatalog;
import com.nedkuj.pathwise.goal.UnknownRoleException;
import com.nedkuj.pathwise.profile.InvalidProfileException;
import com.nedkuj.pathwise.profile.Profile;
import com.nedkuj.pathwise.profile.ProfileService;
import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.UnknownSkillException;
import jakarta.validation.Valid;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Creating and editing a profile through an HTML form. */
@Controller
@RequestMapping("/profiles")
class ProfileFormController {

    private static final String FORM_VIEW = "profile-form";

    private final ProfileService profiles;
    private final RoleCatalog roles;
    private final SkillOptions skills;
    private final PathwiseProperties properties;

    ProfileFormController(
            ProfileService profiles, RoleCatalog roles, SkillOptions skills, PathwiseProperties properties) {
        this.profiles = profiles;
        this.roles = roles;
        this.skills = skills;
        this.properties = properties;
    }

    @ModelAttribute
    void formOptions(Model model) {
        model.addAttribute("roles", roles.all());
        model.addAttribute("skillGroups", skills.groups());
        model.addAttribute("goalKinds", GoalKind.values());
    }

    @GetMapping("/new")
    String newProfile(Model model) {
        model.addAttribute("form", ProfileForm.blank(properties.defaultHoursPerWeek()));
        return FORM_VIEW;
    }

    @PostMapping
    String create(@Valid @ModelAttribute("form") ProfileForm form, BindingResult result, RedirectAttributes redirect) {
        return save(form, result, redirect, () -> profiles.create(form.toRequest()),
                Toast.success("Profile created", "Your gap analysis and learning path are ready."));
    }

    @GetMapping("/{id}/edit")
    String edit(@PathVariable UUID id, Model model) {
        model.addAttribute("form", ProfileForm.of(profiles.get(id)));
        model.addAttribute("profileId", id);
        return FORM_VIEW;
    }

    @PostMapping("/{id}")
    String update(
            @PathVariable UUID id,
            @Valid @ModelAttribute("form") ProfileForm form,
            BindingResult result,
            Model model,
            RedirectAttributes redirect) {
        model.addAttribute("profileId", id);
        return save(form, result, redirect, () -> profiles.replace(id, form.toRequest()),
                Toast.success("Profile saved", "Your path was replanned to match."));
    }

    /** One more skill row for the form, appended by htmx. */
    @GetMapping("/skill-row")
    String skillRow(@RequestParam SkillRowKind kind, Model model) {
        model.addAttribute("kind", kind);
        model.addAttribute("skillId", null);
        model.addAttribute("level", Level.BEGINNER);
        model.addAttribute("years", 0);
        return "fragments/skill-row :: row";
    }

    private String save(
            ProfileForm form,
            BindingResult result,
            RedirectAttributes redirect,
            Supplier<Profile> action,
            Toast toast) {
        if (result.hasErrors()) {
            return FORM_VIEW;
        }
        try {
            var profile = action.get();
            redirect.addFlashAttribute("toast", toast);
            return "redirect:/profiles/" + profile.id();
        } catch (InvalidProfileException | UnknownSkillException | UnknownRoleException e) {
            result.reject("invalid", e.getMessage());
            return FORM_VIEW;
        }
    }
}
