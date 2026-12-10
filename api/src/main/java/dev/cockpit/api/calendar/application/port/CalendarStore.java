package dev.cockpit.api.calendar.application.port;

import dev.cockpit.api.calendar.domain.CalendarEntry;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CalendarStore {

    Optional<CalendarEntry> find(String owner, String uid);

    boolean upsertIfChanged(CalendarEntry entry);

    List<CalendarEntry> deleteEntriesMissingFromFeed(String owner, Instant from, Instant to, List<String> uidsToKeep);

    List<CalendarEntry> between(Instant from, Instant to);
}
