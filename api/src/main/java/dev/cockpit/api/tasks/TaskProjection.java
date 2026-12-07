package dev.cockpit.api.tasks;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class TaskProjection {

    public record Task(UUID id, String title, String assignee, LocalDate dueDate, boolean done, String createdBy) {}

    private final JdbcClient jdbc;

    public TaskProjection(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Applique un événement une seule fois. Renvoie false s'il avait déjà été traité. */
    @Transactional
    public boolean apply(TaskEvent event) {
        int inserted = jdbc.sql("insert into processed_events (event_id) values (:id) on conflict (event_id) do nothing")
                .param("id", event.eventId())
                .update();
        if (inserted == 0) {
            return false;
        }
        switch (event.type()) {
            case "CREATED" -> jdbc.sql("""
                    insert into tasks (id, title, assignee, due_date, created_by, created_at)
                    values (:id, :title, :assignee, :dueDate, :actor, :at)
                    on conflict (id) do nothing
                    """)
                    .param("id", event.taskId())
                    .param("title", event.title())
                    .param("assignee", event.assignee())
                    .param("dueDate", event.dueDate())
                    .param("actor", event.actor())
                    .param("at", Timestamp.from(event.occurredAt()))
                    .update();
            case "COMPLETED" -> jdbc.sql("update tasks set done = true, done_at = :at where id = :id")
                    .param("id", event.taskId())
                    .param("at", Timestamp.from(event.occurredAt()))
                    .update();
            default -> throw new InvalidEventException("Type d'événement inconnu : " + event.type());
        }
        return true;
    }

    @Transactional(readOnly = true)
    public List<Task> findAll() {
        return jdbc.sql("select id, title, assignee, due_date, done, created_by from tasks order by done, created_at")
                .query((rs, n) -> new Task(
                        rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("assignee"),
                        rs.getObject("due_date", LocalDate.class), rs.getBoolean("done"), rs.getString("created_by")))
                .list();
    }
}