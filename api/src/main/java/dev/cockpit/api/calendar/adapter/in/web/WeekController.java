package dev.cockpit.api.calendar.adapter.in.web;

import dev.cockpit.api.calendar.application.CalendarQueries;
import dev.cockpit.api.calendar.domain.CalendarEntry;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
class WeekController {

    private final CalendarQueries calendar;

    WeekController(CalendarQueries calendar) {
        this.calendar = calendar;
    }

    @GetMapping("/api/week")
    List<CalendarEntry> week(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start) {
        return calendar.weekStarting(start);
    }
}
