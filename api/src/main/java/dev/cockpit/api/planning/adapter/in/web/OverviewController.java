package dev.cockpit.api.planning.adapter.in.web;

import dev.cockpit.api.planning.application.ConflictService;
import dev.cockpit.api.planning.application.ReminderService;
import dev.cockpit.api.planning.domain.DayConflict;
import dev.cockpit.api.planning.domain.Notification;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
class OverviewController {

    private static final int DAYS_IN_WEEK = 7;

    private final ConflictService conflicts;
    private final ReminderService reminders;

    OverviewController(ConflictService conflicts, ReminderService reminders) {
        this.conflicts = conflicts;
        this.reminders = reminders;
    }

    @GetMapping("/api/conflicts")
    List<DayConflict> conflicts(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start) {
        return conflicts.between(start, start.plusDays(DAYS_IN_WEEK));
    }

    @GetMapping("/api/notifications")
    List<Notification> notifications() {
        return reminders.latest();
    }
}
