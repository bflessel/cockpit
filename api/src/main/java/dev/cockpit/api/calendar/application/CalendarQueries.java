package dev.cockpit.api.calendar.application;

import dev.cockpit.api.calendar.application.port.CalendarStore;
import dev.cockpit.api.calendar.domain.CalendarEntry;
import dev.cockpit.api.shared.Zones;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class CalendarQueries {

    private static final int DAYS_IN_WEEK = 7;

    private final CalendarStore store;

    public CalendarQueries(CalendarStore store) {
        this.store = store;
    }

    @Transactional(readOnly = true)
    public List<CalendarEntry> between(Instant from, Instant to) {
        return store.between(from, to);
    }

    @Transactional(readOnly = true)
    public List<CalendarEntry> weekStarting(LocalDate firstDay) {
        return store.between(firstDay.atStartOfDay(Zones.PARIS).toInstant(),
                firstDay.plusDays(DAYS_IN_WEEK).atStartOfDay(Zones.PARIS).toInstant());
    }
}
