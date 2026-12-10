package dev.cockpit.api.planning.domain;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

public record PresenceSet(UUID eventId, String person, LocalDate day, String place) implements PlanningEvent {

    public static final String AT_HOME = "MAISON";
    private static final Set<String> KNOWN_PLACES = Set.of(AT_HOME, "BUREAU", "ABSENT");

    public boolean hasValidFields() {
        return eventId != null && person != null && day != null && KNOWN_PLACES.contains(place);
    }
}
