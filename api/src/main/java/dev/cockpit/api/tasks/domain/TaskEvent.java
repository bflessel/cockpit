package dev.cockpit.api.tasks.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public sealed interface TaskEvent permits TaskCreated, TaskCompleted {

    String TOPIC = "cockpit.tasks";

    UUID eventId();

    UUID taskId();

    String actor();

    Instant occurredAt();

    static TaskCreated created(String title, String assignee, LocalDate dueDate, String actor) {
        return new TaskCreated(UUID.randomUUID(), UUID.randomUUID(), title, assignee, dueDate, actor, Instant.now());
    }

    static TaskCompleted completed(UUID taskId, String actor) {
        return new TaskCompleted(UUID.randomUUID(), taskId, actor, Instant.now());
    }
}
