package dev.cockpit.api.planning.adapter.in.web;

import dev.cockpit.api.planning.domain.PlanningEvent;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/planning")
public class PlanningController {

    public static final ZoneId ZONE = ZoneId.of("Europe/Paris");

    record Presence(@NotNull LocalDate day, @Pattern(regexp = "MAISON|BUREAU|ABSENT") String place) {}
    record Unavailable(@NotNull LocalDate day, @NotNull LocalTime start, @NotNull LocalTime end) {}

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    PlanningController(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    @PostMapping("/presence")
    ResponseEntity<Void> presence(@Valid @RequestBody Presence body, Principal me) {
        publish(PlanningEvent.presence(me.getName(), body.day(), body.place()));
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/unavailable")
    ResponseEntity<Void> unavailable(@Valid @RequestBody Unavailable body, Principal me) {
        if (!body.end().isAfter(body.start())) return ResponseEntity.badRequest().build();
        addUnavailability(me.getName(), body.day(), body.start(), body.end());
        return ResponseEntity.accepted().build();
    }

    /** Réutilisé demain par la saisie en langage naturel. */
    public void addUnavailability(String person, LocalDate day, LocalTime start, LocalTime end) {
        publish(PlanningEvent.unavailable(person, day,
                day.atTime(start).atZone(ZONE).toInstant(), day.atTime(end).atZone(ZONE).toInstant()));
    }

    private void publish(PlanningEvent event) {
        try {
            kafka.send(PlanningEvent.TOPIC, event.person(), json.writeValueAsString(event)).get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("Kafka n'a pas confirmé l'événement " + event.eventId(), e);
        }
    }
}