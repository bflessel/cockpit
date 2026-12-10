package dev.cockpit.api.tasks.domain;

import java.time.Instant;
import java.util.UUID;

public record TaskCompleted(UUID eventId, UUID taskId, String actor, Instant occurredAt) implements TaskEvent {}
