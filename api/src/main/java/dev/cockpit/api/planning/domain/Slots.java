package dev.cockpit.api.planning.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Recherche de créneaux libres : fonction pure, sans base ni modèle. */
public final class Slots {

    public record Interval(Instant start, Instant end) {}

    private Slots() {}

    /** Les plages libres d'au moins minDuration dans la fenêtre, une fois retirées les plages occupées. */
    public static List<Interval> free(List<Interval> busy, Interval window, Duration minDuration) {
        List<Interval> sorted = new ArrayList<>(busy);
        sorted.sort(Comparator.comparing(Interval::start));
        List<Interval> free = new ArrayList<>();
        Instant cursor = window.start();
        for (Interval b : sorted) {
            if (!b.end().isAfter(cursor)) continue;              // déjà dépassée
            if (!b.start().isBefore(window.end())) break;        // après la fenêtre
            if (b.start().isAfter(cursor) && Duration.between(cursor, b.start()).compareTo(minDuration) >= 0) {
                free.add(new Interval(cursor, b.start()));
            }
            if (b.end().isAfter(cursor)) cursor = b.end();
        }
        if (cursor.isBefore(window.end()) && Duration.between(cursor, window.end()).compareTo(minDuration) >= 0) {
            free.add(new Interval(cursor, window.end()));
        }
        return free;
    }
}