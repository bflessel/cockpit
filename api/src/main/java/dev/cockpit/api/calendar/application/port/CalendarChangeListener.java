package dev.cockpit.api.calendar.application.port;

import java.time.Instant;

public interface CalendarChangeListener {

    void entriesChangedBetween(Instant start, Instant end);
}
