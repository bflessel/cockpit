package dev.cockpit.api.planning.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class Slots {

    public record Interval(Instant start, Instant end) {}

    private Slots() {}

    public static List<Interval> free(List<Interval> busy, Interval window, Duration minDuration) {
        List<Interval> sorted = new ArrayList<>(busy);
        sorted.sort(Comparator.comparing(Interval::start));
        List<Interval> free = new ArrayList<>();
        Instant cursor = window.start();
        for (Interval b : sorted) {
            boolean alreadyPassed = !b.end().isAfter(cursor);
            if (alreadyPassed) continue;
            boolean afterWindow = !b.start().isBefore(window.end());
            if (afterWindow) break;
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
