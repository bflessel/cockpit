package dev.cockpit.api.planning.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public sealed interface PlanningEvent permits PresenceSet, UnavailabilityAdded {

    String TOPIC = "cockpit.planning";

    UUID eventId();

    String person();

    static PresenceSet presence(String person, LocalDate day, String place) {
        return new PresenceSet(UUID.randomUUID(), person, day, place);
    }

    static UnavailabilityAdded unavailable(String person, LocalDate day, Instant start, Instant end) {
        return new UnavailabilityAdded(UUID.randomUUID(), person, day, UUID.randomUUID(), start, end);
    }
}
