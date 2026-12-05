package com.nedkuj.pathwise.gap;

import com.nedkuj.pathwise.profile.ProfileService;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class GapController {

    private final ProfileService profiles;
    private final GapAnalyzer analyzer;

    GapController(ProfileService profiles, GapAnalyzer analyzer) {
        this.profiles = profiles;
        this.analyzer = analyzer;
    }

    @GetMapping("/api/profiles/{id}/gaps")
    GapAnalysis gaps(@PathVariable UUID id) {
        return analyzer.analyze(profiles.get(id));
    }
}
