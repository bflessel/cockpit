package dev.cockpit.api.activity.domain;

import java.time.Instant;

public record ActivityLine(String kind, String actor, String title, Instant at) {}
