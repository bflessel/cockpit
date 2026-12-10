package dev.cockpit.api.planning.adapter.in.web;

import dev.cockpit.api.planning.application.PlanningCommands;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;

@RestController
@RequestMapping("/api/planning")
class PlanningController {

    record Presence(@NotNull LocalDate day, @NotNull @Pattern(regexp = "MAISON|BUREAU|ABSENT") String place) {}
    record Unavailable(@NotNull LocalDate day, @NotNull LocalTime start, @NotNull LocalTime end) {}

    private final PlanningCommands commands;

    PlanningController(PlanningCommands commands) {
        this.commands = commands;
    }

    @PostMapping("/presence")
    ResponseEntity<Void> presence(@Valid @RequestBody Presence body, Principal me) {
        commands.setPresence(me.getName(), body.day(), body.place());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/unavailable")
    ResponseEntity<Void> unavailable(@Valid @RequestBody Unavailable body, Principal me) {
        if (!body.end().isAfter(body.start())) return ResponseEntity.badRequest().build();
        commands.addUnavailability(me.getName(), body.day(), body.start(), body.end());
        return ResponseEntity.accepted().build();
    }
}
