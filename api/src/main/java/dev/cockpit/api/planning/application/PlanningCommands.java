package dev.cockpit.api.planning.application;

import dev.cockpit.api.planning.application.port.PlanningEventPublisher;
import dev.cockpit.api.planning.domain.PlanningEvent;
import dev.cockpit.api.shared.Zones;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;

@Service
public class PlanningCommands {

    private final PlanningEventPublisher publisher;

    public PlanningCommands(PlanningEventPublisher publisher) {
        this.publisher = publisher;
    }

    public void setPresence(String person, LocalDate day, String place) {
        publisher.publishAndWaitForAcknowledgement(PlanningEvent.presence(person, day, place));
    }

    public void addUnavailability(String person, LocalDate day, LocalTime start, LocalTime end) {
        publisher.publishAndWaitForAcknowledgement(PlanningEvent.unavailable(person, day,
                day.atTime(start).atZone(Zones.PARIS).toInstant(), day.atTime(end).atZone(Zones.PARIS).toInstant()));
    }
}
