package dev.cockpit.api.calendar.domain;

import java.time.Instant;

public record CalendarEntry(String owner, String uid, String summary, Instant start, Instant end, boolean allDay) {}
