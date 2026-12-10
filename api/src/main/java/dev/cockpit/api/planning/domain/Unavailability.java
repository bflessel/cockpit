package dev.cockpit.api.planning.domain;

import java.time.Instant;

public record Unavailability(String person, Instant start, Instant end) {}
