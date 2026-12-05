package com.nedkuj.pathwise.daily;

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
@RequestMapping("/api/profiles/{profileId}")
class DailyController {

    private final DailyRoutineService routines;

    DailyController(DailyRoutineService routines) {
        this.routines = routines;
    }

    @PutMapping("/routine")
    TodaysBite start(@PathVariable UUID profileId, @Valid @RequestBody RoutineRequest request) {
        return routines.start(profileId, request.minutesPerDay());
    }

    @DeleteMapping("/routine")
    ResponseEntity<Void> stop(@PathVariable UUID profileId) {
        routines.stop(profileId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/today")
    TodaysBite today(@PathVariable UUID profileId) {
        return routines.today(profileId);
    }

    @PostMapping("/today/done")
    TodaysBite done(@PathVariable UUID profileId) {
        return routines.logSession(profileId);
    }
}
