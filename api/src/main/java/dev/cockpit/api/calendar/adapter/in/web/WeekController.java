package dev.cockpit.api.calendar.adapter.in.web;

import dev.cockpit.api.calendar.adapter.out.jdbc.CalendarStore;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@RestController
class WeekController {

    private static final ZoneId ZONE = ZoneId.of("Europe/Paris");
    private final CalendarStore store;

    WeekController(CalendarStore store) {
        this.store = store;
    }

    @GetMapping("/api/week")
    List<CalendarStore.Row> week(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start) {
        return store.between(start.atStartOfDay(ZONE).toInstant(), start.plusDays(7).atStartOfDay(ZONE).toInstant());
    }
}