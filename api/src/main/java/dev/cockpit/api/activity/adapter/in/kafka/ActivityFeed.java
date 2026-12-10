package dev.cockpit.api.activity.adapter.in.kafka;

import dev.cockpit.api.live.LiveHub;
import dev.cockpit.api.tasks.domain.InvalidEventException;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

/** Un deuxième lecteur du topic des tâches : il ne tient pas l'état, il raconte ce qui s'est passé. */
@Component
public class ActivityFeed {

    public record Line(String kind, String actor, String title, Instant at) {}

    private final JdbcClient jdbc;
    private final LiveHub live;
    private final JsonMapper json;

    public ActivityFeed(JdbcClient jdbc, LiveHub live, JsonMapper json) {
        this.jdbc = jdbc;
        this.live = live;
        this.json = json;
    }

    // Un autre id, donc un autre groupe : ses offsets sont indépendants de ceux de la projection.
    @KafkaListener(id = "activity", topics = TaskEvent.TOPIC)
    void on(String payload) {
        TaskEvent event;
        try {
            event = json.readValue(payload, TaskEvent.class);
        } catch (Exception e) {
            throw new InvalidEventException("Événement illisible", e);
        }
        // « terminée » ne porte pas de titre : on le reprend dans nos propres lignes, pas dans la projection.
        String title = event.title() != null ? event.title()
                : jdbc.sql("select title from activity where task_id = :id and kind = 'CREATED'")
                .param("id", event.taskId()).query(String.class).optional().orElse(null);
        int inserted = jdbc.sql("""
                insert into activity (event_id, task_id, kind, actor, title, at)
                values (:eventId, :taskId, :kind, :actor, :title, :at)
                on conflict (event_id) do nothing
                """)
                .param("eventId", event.eventId()).param("taskId", event.taskId()).param("kind", event.type())
                .param("actor", event.actor()).param("title", title).param("at", Timestamp.from(event.occurredAt()))
                .update();
        if (inserted == 1) live.broadcast("activity");
    }

    public List<Line> latest() {
        return jdbc.sql("select kind, actor, title, at from activity order by at desc limit 30")
                .query((rs, n) -> new Line(rs.getString("kind"), rs.getString("actor"), rs.getString("title"),
                        rs.getTimestamp("at").toInstant()))
                .list();
    }
}