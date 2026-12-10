package dev.cockpit.api.tasks.adapter.out.jdbc;

import dev.cockpit.api.tasks.application.port.TaskStore;
import dev.cockpit.api.tasks.domain.Task;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Adaptateur de sortie : l'état des tâches dans PostgreSQL. */
@Repository
class JdbcTaskStore implements TaskStore {

    private final JdbcClient jdbc;

    JdbcTaskStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean markProcessed(UUID eventId) {
        return jdbc.sql("insert into processed_events (event_id) values (:id) on conflict (event_id) do nothing")
            .param("id", eventId)
            .update() == 1;
    }

    @Override
    public void create(TaskEvent created) {
        jdbc.sql("""
                insert into tasks (id, title, assignee, due_date, created_by, created_at)
                values (:id, :title, :assignee, :dueDate, :actor, :at)
                on conflict (id) do nothing
                """)
            .param("id", created.taskId())
            .param("title", created.title())
            .param("assignee", created.assignee())
            .param("dueDate", created.dueDate())
            .param("actor", created.actor())
            .param("at", Timestamp.from(created.occurredAt()))
            .update();
    }

    @Override
    public void complete(UUID taskId, Instant at) {
        jdbc.sql("update tasks set done = true, done_at = :at where id = :id")
            .param("id", taskId)
            .param("at", Timestamp.from(at))
            .update();
    }

    @Override
    public List<Task> findAll() {
        return jdbc.sql("select id, title, assignee, due_date, done, created_by from tasks order by done, created_at")
            .query((rs, n) -> new Task(
                rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("assignee"),
                rs.getObject("due_date", LocalDate.class), rs.getBoolean("done"), rs.getString("created_by")))
            .list();
    }
}
