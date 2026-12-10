package dev.cockpit.api.calendar.adapter.in.kafka;

import dev.cockpit.api.calendar.adapter.out.jdbc.CalendarStore;
import dev.cockpit.api.calendar.domain.CalendarEvent;

import dev.cockpit.api.live.LiveHub;
import dev.cockpit.api.planning.application.ConflictService;
import dev.cockpit.api.tasks.domain.InvalidEventException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

@Component
public class CalendarProjection {

    private final JdbcClient jdbc;
    private final CalendarStore store;
    private final TransactionTemplate transaction;
    private final LiveHub live;
    private final JsonMapper json;
    private final ConflictService conflicts;

    public CalendarProjection(JdbcClient jdbc, CalendarStore store, TransactionTemplate transaction,
                              LiveHub live, JsonMapper json, ConflictService conflicts) {
        this.jdbc = jdbc;
        this.store = store;
        this.transaction = transaction;
        this.live = live;
        this.json = json;
        this.conflicts = conflicts;
    }

    @KafkaListener(id = "calendar-projection", topics = CalendarEvent.TOPIC)
    void on(String payload) {
        CalendarEvent event;
        try {
            event = json.readValue(payload, CalendarEvent.class);
        } catch (Exception e) {
            throw new InvalidEventException("Rendez-vous illisible", e);      // définitif : pas de nouvelle tentative
        }
        if (event.uid() == null || event.start() == null || event.end() == null) {
            throw new InvalidEventException("Rendez-vous incomplet");
        }
        // Une seule transaction : noter l'événement comme traité ET mettre la table à jour.
        boolean applied = Boolean.TRUE.equals(transaction.execute(status -> {
            int inserted = jdbc.sql("insert into processed_events (event_id) values (:id) on conflict (event_id) do nothing")
                    .param("id", event.eventId()).update();
            if (inserted == 0) return false;
            store.upsert(event);
            conflicts.refresh(event.start().atZone(java.time.ZoneId.of("Europe/Paris")).toLocalDate());

            return true;
        }));
        if (applied) live.broadcast("week");
    }
}