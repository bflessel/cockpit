package dev.cockpit.api.calendar.domain;

import java.util.UUID;

public sealed interface CalendarEvent permits CalendarEntryChanged, CalendarFeedSynced {

    String TOPIC = "cockpit.calendar";

    UUID eventId();

    String owner();
}
