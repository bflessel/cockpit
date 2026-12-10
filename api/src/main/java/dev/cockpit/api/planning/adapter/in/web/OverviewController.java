package dev.cockpit.api.planning.adapter.in.web;

import dev.cockpit.api.planning.application.ConflictService;
import dev.cockpit.api.planning.application.Reminders;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
class OverviewController {

    private final ConflictService conflicts;
    private final Reminders reminders;

    OverviewController(ConflictService conflicts, Reminders reminders) {
        this.conflicts = conflicts;
        this.reminders = reminders;
    }

    @GetMapping("/api/conflicts")
    List<ConflictService.Row> conflicts(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start) {
        return conflicts.between(start, start.plusDays(7));
    }

    @GetMapping("/api/notifications")
    List<Reminders.Notification> notifications() {
        return reminders.latest();
    }
}