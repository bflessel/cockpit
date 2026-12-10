package dev.cockpit.api.activity.adapter.out.jdbc;

import dev.cockpit.api.activity.application.port.ActivityStore;
import dev.cockpit.api.activity.domain.ActivityLine;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class JdbcActivityStore implements ActivityStore {

    private final JdbcClient jdbc;

    JdbcActivityStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<String> titleOfCreatedTask(UUID taskId) {
        return jdbc.sql("select title from activity where task_id = :id and kind = 'CREATED'")
                .param("id", taskId).query(String.class).optional();
    }

    @Override
    public boolean appendIfNew(UUID eventId, UUID taskId, ActivityLine line) {
        return jdbc.sql("""
                insert into activity (event_id, task_id, kind, actor, title, at)
                values (:eventId, :taskId, :kind, :actor, :title, :at)
                on conflict (event_id) do nothing
                """)
                .param("eventId", eventId).param("taskId", taskId).param("kind", line.kind())
                .param("actor", line.actor()).param("title", line.title()).param("at", Timestamp.from(line.at()))
                .update() == 1;
    }

    @Override
    public List<ActivityLine> latest() {
        return jdbc.sql("select kind, actor, title, at from activity order by at desc limit 30")
                .query((rs, n) -> new ActivityLine(rs.getString("kind"), rs.getString("actor"), rs.getString("title"),
                        rs.getTimestamp("at").toInstant()))
                .list();
    }
}
