package dev.cockpit.api.planning.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class Conflicts {

    public static final String UNAVAILABLE = "INDISPO";
    public static final String CALENDAR = "AGENDA";
    static final String SINGLE_HOME_OFFICE_RULE = "BUREAU";
    static final String UNAVAILABLE_DURING_APPOINTMENT_RULE = "AGENDA";

    public record Slot(String person, String kind, String label, Instant start, Instant end) {
        boolean overlaps(Slot other) {
            return start.isBefore(other.end) && other.start.isBefore(end);
        }
    }

    public record Conflict(String rule, String message, Instant start, Instant end) {}

    private Conflicts() {}

    public static List<Conflict> detect(List<Slot> slots, boolean bothWorkFromHome) {
        List<Conflict> conflicts = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++) {
            for (int j = i + 1; j < slots.size(); j++) {
                Slot a = slots.get(i), b = slots.get(j);
                if (!a.overlaps(b)) continue;
                Instant overlapStart = a.start().isAfter(b.start()) ? a.start() : b.start();
                Instant overlapEnd = a.end().isBefore(b.end()) ? a.end() : b.end();

                if (bothWorkFromHome && bothUnavailableAtOnce(a, b)) {
                    conflicts.add(new Conflict(SINGLE_HOME_OFFICE_RULE,
                            "Vous êtes tous les deux pris en même temps à la maison", overlapStart, overlapEnd));
                }
                if (appointmentDuringOwnUnavailability(a, b)) {
                    Slot appointment = a.kind().equals(CALENDAR) ? a : b;
                    conflicts.add(new Conflict(UNAVAILABLE_DURING_APPOINTMENT_RULE,
                            appointment.person() + " n'est pas disponible pour « " + appointment.label() + " »",
                            overlapStart, overlapEnd));
                }
            }
        }
        return conflicts;
    }

    private static boolean bothUnavailableAtOnce(Slot a, Slot b) {
        return !a.person().equals(b.person()) && a.kind().equals(UNAVAILABLE) && b.kind().equals(UNAVAILABLE);
    }

    private static boolean appointmentDuringOwnUnavailability(Slot a, Slot b) {
        return a.person().equals(b.person()) && !a.kind().equals(b.kind());
    }
}
