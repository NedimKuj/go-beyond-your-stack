package com.nedkuj.pathwise.gap;

import com.nedkuj.pathwise.profile.ProfileService;
import com.nedkuj.pathwise.web.ApiDocs;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = ApiDocs.GAPS)
class GapController {

    private final ProfileService profiles;
    private final GapAnalyzer analyzer;

    GapController(ProfileService profiles, GapAnalyzer analyzer) {
        this.profiles = profiles;
        this.analyzer = analyzer;
    }

    @Operation(
            summary = "Analyse the gaps to the goal",
            description = "Each skill the goal needs that the profile lacks or knows too little of, why it "
                    + "is missing, and its estimated hours. Skills the profile already covers and head "
                    + "starts from related skills are listed too.")
    @ApiResponse(responseCode = "200", description = "The gap analysis", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @GetMapping("/api/profiles/{id}/gaps")
    GapAnalysis gaps(@PathVariable UUID id) {
        return analyzer.analyze(profiles.get(id));
    }
}
