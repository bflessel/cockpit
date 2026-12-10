package dev.cockpit.api.tasks.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record TaskEvent(UUID eventId, String type, UUID taskId, String title, String assignee,
                        LocalDate dueDate, String actor, Instant occurredAt) {

    public static final String TOPIC = "cockpit.tasks";

    public static TaskEvent created(String title, String assignee, LocalDate dueDate, String actor) {
        return new TaskEvent(UUID.randomUUID(), "CREATED", UUID.randomUUID(), title, assignee, dueDate, actor, Instant.now());
    }

    public static TaskEvent completed(UUID taskId, String actor) {
        return new TaskEvent(UUID.randomUUID(), "COMPLETED", taskId, null, null, null, actor, Instant.now());
    }
}