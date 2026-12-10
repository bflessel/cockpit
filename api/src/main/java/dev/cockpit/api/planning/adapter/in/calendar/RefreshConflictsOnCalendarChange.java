package dev.cockpit.api.planning.adapter.in.calendar;

import dev.cockpit.api.calendar.application.port.CalendarChangeListener;
import dev.cockpit.api.planning.application.ConflictService;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
class RefreshConflictsOnCalendarChange implements CalendarChangeListener {

    private final ConflictService conflicts;

    RefreshConflictsOnCalendarChange(ConflictService conflicts) {
        this.conflicts = conflicts;
    }

    @Override
    public void entriesChangedBetween(Instant start, Instant end) {
        conflicts.refreshEveryDayTouchedBy(start, end);
    }
}
