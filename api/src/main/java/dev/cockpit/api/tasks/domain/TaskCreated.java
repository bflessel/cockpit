package dev.cockpit.api.tasks.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record TaskCreated(UUID eventId, UUID taskId, String title, String assignee, LocalDate dueDate,
                          String actor, Instant occurredAt) implements TaskEvent {}
