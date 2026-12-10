package dev.cockpit.api.calendar.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CalendarFeedSynced(UUID eventId, String owner, Instant from, Instant to, List<String> uids)
        implements CalendarEvent {

    public static CalendarFeedSynced of(String owner, Instant from, Instant to, List<String> uidsStillInFeed) {
        return new CalendarFeedSynced(UUID.randomUUID(), owner, from, to, List.copyOf(uidsStillInFeed));
    }

    public boolean hasAllRequiredFields() {
        return owner != null && from != null && to != null && uids != null;
    }
}
