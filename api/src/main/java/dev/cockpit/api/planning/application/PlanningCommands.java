package dev.cockpit.api.planning.application;

import dev.cockpit.api.planning.domain.PlanningEvent;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.concurrent.TimeUnit;

/** Cas d'usage : dire où l'on travaille, ou quand on n'est pas joignable. On publie un fait, rien n'est écrit ici. */
@Service
public class PlanningCommands {

    public static final ZoneId ZONE = ZoneId.of("Europe/Paris");

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    public PlanningCommands(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    public void setPresence(String person, LocalDate day, String place) {
        publish(PlanningEvent.presence(person, day, place));
    }

    public void addUnavailability(String person, LocalDate day, LocalTime start, LocalTime end) {
        publish(PlanningEvent.unavailable(person, day,
                day.atTime(start).atZone(ZONE).toInstant(), day.atTime(end).atZone(ZONE).toInstant()));
    }

    private void publish(PlanningEvent event) {
        try {
            // Clé = la personne : tous ses événements de planning restent dans l'ordre.
            kafka.send(PlanningEvent.TOPIC, event.person(), json.writeValueAsString(event)).get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("Kafka n'a pas confirmé l'événement " + event.eventId(), e);
        }
    }
}
