package dev.cockpit.api.planning.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Détection des conflits d'une journée. Fonction pure : des données en entrée, des conflits en sortie,
 * aucune base ni Kafka. C'est ce qui la rend testable en une milliseconde.
 */
public final class Conflicts {

    /** Une plage de temps d'une personne. kind vaut "INDISPO" ou "AGENDA". */
    public record Slot(String person, String kind, String label, Instant start, Instant end) {
        boolean overlaps(Slot other) {
            return start.isBefore(other.end) && other.start.isBefore(end);
        }
    }

    public record Conflict(String rule, String message, Instant start, Instant end) {}

    private Conflicts() {}

    /**
     * @param slots      toutes les plages de la journée, des deux personnes
     * @param bothAtHome vrai si les deux télétravaillent ce jour-là
     */
    public static List<Conflict> detect(List<Slot> slots, boolean bothAtHome) {
        List<Conflict> conflicts = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++) {
            for (int j = i + 1; j < slots.size(); j++) {
                Slot a = slots.get(i), b = slots.get(j);
                if (!a.overlaps(b)) continue;
                Instant start = a.start().isAfter(b.start()) ? a.start() : b.start();
                Instant end = a.end().isBefore(b.end()) ? a.end() : b.end();

                // Règle 1 : deux indisponibilités en même temps, à la maison tous les deux : un seul bureau.
                if (bothAtHome && !a.person().equals(b.person())
                        && a.kind().equals("INDISPO") && b.kind().equals("INDISPO")) {
                    conflicts.add(new Conflict("BUREAU",
                            "Vous êtes tous les deux pris en même temps à la maison", start, end));
                }
                // Règle 2 : la même personne a un rendez-vous d'agenda pendant une indisponibilité.
                if (a.person().equals(b.person()) && !a.kind().equals(b.kind())) {
                    Slot agenda = a.kind().equals("AGENDA") ? a : b;
                    conflicts.add(new Conflict("AGENDA",
                            agenda.person() + " n'est pas disponible pour « " + agenda.label() + " »", start, end));
                }
            }
        }
        return conflicts;
    }
}