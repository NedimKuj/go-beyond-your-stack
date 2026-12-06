package com.nedkuj.pathwise.daily;

import com.nedkuj.pathwise.web.ApiDocs;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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

@RestController
@Tag(name = ApiDocs.DAILY)
@RequestMapping("/api/profiles/{profileId}")
class DailyController {

    private final DailyRoutineService routines;

    DailyController(DailyRoutineService routines) {
        this.routines = routines;
    }

    @Operation(
            summary = "Start or change the daily routine",
            description = "Sets the minutes a day, from 5 to 120, and returns today's bite.")
    @ApiResponse(responseCode = "200", description = "Today's bite at the new budget", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @ApiResponse(responseCode = "400", description = "The body failed validation")
    @PutMapping("/routine")
    TodaysBite start(@PathVariable UUID profileId, @Valid @RequestBody RoutineRequest request) {
        return routines.start(profileId, request.minutesPerDay());
    }

    @Operation(summary = "Stop the daily routine")
    @ApiResponse(responseCode = "204", description = "Stopped")
    @ApiResponse(responseCode = "404", description = "No profile with this id")
    @DeleteMapping("/routine")
    ResponseEntity<Void> stop(@PathVariable UUID profileId) {
        routines.stop(profileId);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Get today's bite",
            description = "The session of the current step that fits today's minutes, what to open and do, "
                    + "and the finish date at this pace.")
    @ApiResponse(responseCode = "200", description = "Today's bite", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id, or no daily routine yet")
    @GetMapping("/today")
    TodaysBite today(@PathVariable UUID profileId) {
        return routines.today(profileId);
    }

    @Operation(
            summary = "Log today's session",
            description = "Marks today's session done; the next one picks up where it left off.")
    @ApiResponse(responseCode = "200", description = "Today's bite, logged", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No profile with this id, or no daily routine yet")
    @PostMapping("/today/done")
    TodaysBite done(@PathVariable UUID profileId) {
        return routines.logSession(profileId);
    }
}
