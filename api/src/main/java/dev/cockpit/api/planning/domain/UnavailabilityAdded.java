package dev.cockpit.api.planning.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record UnavailabilityAdded(UUID eventId, String person, LocalDate day, UUID unavailabilityId,
                                  Instant start, Instant end) implements PlanningEvent {

    public boolean hasValidFields() {
        return eventId != null && person != null && unavailabilityId != null
                && start != null && end != null && end.isAfter(start);
    }
}
