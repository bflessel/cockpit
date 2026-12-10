package dev.cockpit.api.planning.adapter.in.kafka;

import dev.cockpit.api.live.LiveHub;
import dev.cockpit.api.planning.application.ConflictService;
import dev.cockpit.api.planning.domain.PlanningEvent;
import dev.cockpit.api.tasks.domain.InvalidEventException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.sql.Timestamp;
import java.util.Set;

/**
 * Tient à jour la présence (maison, bureau, absent) et les indisponibilités à partir du topic du planning,
 * puis recalcule les conflits des journées touchées.
 */
@Component
public class PlanningProjection {

    private static final Set<String> PLACES = Set.of("MAISON", "BUREAU", "ABSENT");

    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final ConflictService conflicts;
    private final LiveHub live;
    private final JsonMapper json;

    public PlanningProjection(JdbcClient jdbc, TransactionTemplate transaction, ConflictService conflicts,
                              LiveHub live, JsonMapper json) {
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.conflicts = conflicts;
        this.live = live;
        this.json = json;
    }

    @KafkaListener(id = "planning-projection", topics = PlanningEvent.TOPIC)
    void on(String payload) {
        PlanningEvent event;
        try {
            event = json.readValue(payload, PlanningEvent.class);
        } catch (Exception e) {
            throw new InvalidEventException("Événement de planning illisible", e);
        }
        validate(event);
        // Une seule transaction : noter l'événement comme traité, écrire, recalculer les conflits.
        boolean applied = Boolean.TRUE.equals(transaction.execute(status -> {
            int fresh = jdbc.sql("insert into processed_events (event_id) values (:id) on conflict (event_id) do nothing")
                    .param("id", event.eventId()).update();
            if (fresh == 0) return false;
            switch (event.type()) {
                case "PRESENCE_SET" -> {
                    jdbc.sql("""
                            insert into presence (day, person, place) values (:day, :person, :place)
                            on conflict (day, person) do update set place = excluded.place
                            """)
                            .param("day", event.day()).param("person", event.person()).param("place", event.place())
                            .update();
                    conflicts.refresh(event.day());
                }
                case "UNAVAILABLE_ADDED" -> {
                    jdbc.sql("""
                            insert into unavailability (id, person, starts_at, ends_at) values (:id, :person, :start, :end)
                            on conflict (id) do nothing
                            """)
                            .param("id", event.unavailabilityId()).param("person", event.person())
                            .param("start", Timestamp.from(event.start())).param("end", Timestamp.from(event.end()))
                            .update();
                    conflicts.refresh(event.start(), event.end());
                }
                default -> throw new IllegalStateException("déjà vérifié par validate");
            }
            return true;
        }));
        if (applied) live.broadcast("planning");
    }

    /** Ce qu'aucune nouvelle tentative ne réparera part directement dans le topic de rebut. */
    private static void validate(PlanningEvent e) {
        if (e.eventId() == null || e.person() == null || e.type() == null) {
            throw new InvalidEventException("Événement de planning incomplet");
        }
        switch (e.type()) {
            case "PRESENCE_SET" -> {
                if (e.day() == null || !PLACES.contains(e.place())) throw new InvalidEventException("Présence invalide");
            }
            case "UNAVAILABLE_ADDED" -> {
                if (e.unavailabilityId() == null || e.start() == null || e.end() == null || !e.end().isAfter(e.start())) {
                    throw new InvalidEventException("Indisponibilité invalide");
                }
            }
            default -> throw new InvalidEventException("Type d'événement inconnu : " + e.type());
        }
    }
}
