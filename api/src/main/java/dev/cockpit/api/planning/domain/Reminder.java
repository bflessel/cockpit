package dev.cockpit.api.planning.domain;

import java.util.UUID;

public record Reminder(UUID eventId, String message) {

    public static final String TOPIC = "cockpit.reminders";
}
