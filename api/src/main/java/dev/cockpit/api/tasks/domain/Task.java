package dev.cockpit.api.tasks.domain;

import java.time.LocalDate;
import java.util.UUID;

/** Une tâche telle que l'application la montre. */
public record Task(UUID id, String title, String assignee, LocalDate dueDate, boolean done, String createdBy) {}
