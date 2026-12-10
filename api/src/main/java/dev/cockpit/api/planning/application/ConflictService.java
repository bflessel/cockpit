package dev.cockpit.api.planning.application;

import dev.cockpit.api.calendar.application.CalendarQueries;
import dev.cockpit.api.calendar.domain.CalendarEntry;
import dev.cockpit.api.planning.application.port.ConflictStore;
import dev.cockpit.api.planning.application.port.PlanningStore;
import dev.cockpit.api.planning.domain.Conflicts;
import dev.cockpit.api.planning.domain.DayConflict;
import dev.cockpit.api.planning.domain.Slots;
import dev.cockpit.api.shared.Zones;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class ConflictService {

    private static final int MAX_DAYS_REFRESHED_AT_ONCE = 31;
    private static final int BOTH_PEOPLE = 2;

    private final PlanningStore planning;
    private final ConflictStore conflicts;
    private final CalendarQueries calendar;

    public ConflictService(PlanningStore planning, ConflictStore conflicts, CalendarQueries calendar) {
        this.planning = planning;
        this.conflicts = conflicts;
        this.calendar = calendar;
    }

    @Transactional
    public void refresh(LocalDate day) {
        Instant from = day.atStartOfDay(Zones.PARIS).toInstant();
        Instant to = day.plusDays(1).atStartOfDay(Zones.PARIS).toInstant();

        List<Conflicts.Slot> slots = new ArrayList<>();
        for (var u : planning.unavailabilitiesOverlapping(from, to)) {
            slots.add(new Conflicts.Slot(u.person(), Conflicts.UNAVAILABLE, "", u.start(), u.end()));
        }
        for (CalendarEntry e : timedAppointments(from, to)) {
            slots.add(new Conflicts.Slot(e.owner(), Conflicts.CALENDAR, e.summary(), e.start(), e.end()));
        }
        boolean bothWorkFromHome = planning.peopleAtHome(day) >= BOTH_PEOPLE;
        conflicts.replaceConflictsOfDay(day, Conflicts.detect(slots, bothWorkFromHome));
    }

    @Transactional
    public void refreshEveryDayTouchedBy(Instant start, Instant end) {
        LocalDate first = start.atZone(Zones.PARIS).toLocalDate();
        LocalDate last = end.minusNanos(1).atZone(Zones.PARIS).toLocalDate();
        if (last.isBefore(first)) last = first;
        if (last.isAfter(first.plusDays(MAX_DAYS_REFRESHED_AT_ONCE))) last = first.plusDays(MAX_DAYS_REFRESHED_AT_ONCE);
        for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
            refresh(day);
        }
    }

    @Transactional(readOnly = true)
    public List<DayConflict> between(LocalDate from, LocalDate toExclusive) {
        return conflicts.between(from, toExclusive);
    }

    @Transactional(readOnly = true)
    public List<Slots.Interval> busy(Instant from, Instant to) {
        List<Slots.Interval> busy = new ArrayList<>();
        for (var u : planning.unavailabilitiesOverlapping(from, to)) {
            busy.add(new Slots.Interval(u.start(), u.end()));
        }
        for (CalendarEntry e : timedAppointments(from, to)) {
            busy.add(new Slots.Interval(e.start(), e.end()));
        }
        return busy;
    }

    private List<CalendarEntry> timedAppointments(Instant from, Instant to) {
        return calendar.between(from, to).stream()
                .filter(e -> !e.allDay())
                .toList();
    }
}
