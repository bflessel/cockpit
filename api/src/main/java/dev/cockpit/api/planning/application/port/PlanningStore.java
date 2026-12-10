package dev.cockpit.api.planning.application.port;

import dev.cockpit.api.planning.domain.PresenceSet;
import dev.cockpit.api.planning.domain.Unavailability;
import dev.cockpit.api.planning.domain.UnavailabilityAdded;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface PlanningStore {

    boolean markProcessedIfNew(UUID eventId);

    void setPresence(PresenceSet presence);

    void addUnavailability(UnavailabilityAdded unavailability);

    List<Unavailability> unavailabilitiesOverlapping(Instant from, Instant to);

    int peopleAtHome(LocalDate day);
}
