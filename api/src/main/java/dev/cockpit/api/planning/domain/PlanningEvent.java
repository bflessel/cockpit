package dev.cockpit.api.planning.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record PlanningEvent(UUID eventId, String type, String person, LocalDate day, String place,
                            UUID unavailabilityId, Instant start, Instant end) {

    public static final String TOPIC = "cockpit.planning";

    public static PlanningEvent presence(String person, LocalDate day, String place) {
        return new PlanningEvent(UUID.randomUUID(), "PRESENCE_SET", person, day, place, null, null, null);
    }

    public static PlanningEvent unavailable(String person, LocalDate day, Instant start, Instant end) {
        return new PlanningEvent(UUID.randomUUID(), "UNAVAILABLE_ADDED", person, day, null, UUID.randomUUID(), start, end);
    }
}