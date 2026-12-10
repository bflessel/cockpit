package dev.cockpit.api.planning.domain;

import java.time.Instant;
import java.time.LocalDate;

public record DayConflict(LocalDate day, String rule, String message, Instant start, Instant end) {}
