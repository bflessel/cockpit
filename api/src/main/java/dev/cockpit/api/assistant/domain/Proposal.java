package dev.cockpit.api.assistant.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public record Proposal(Kind kind, String title, LocalDate date, LocalTime start, LocalTime end,
                       String assignee, boolean understood) {

    public enum Kind { TASK, UNAVAILABILITY }

    public static final String NOT_UNDERSTOOD = "Je n'ai pas compris. Reformule avec quoi, quand et qui.";
    private static final int MAX_TITLE_LENGTH = 120;

    public List<String> problems(LocalDate today, Set<String> knownPeople) {
        List<String> problems = new ArrayList<>();
        if (!understood || kind == null) {
            problems.add(NOT_UNDERSTOOD);
            return problems;
        }
        if (title == null || title.isBlank() || title.length() > MAX_TITLE_LENGTH) problems.add("Titre manquant ou trop long");
        if (date == null) problems.add("Date manquante");
        else if (date.isBefore(today)) problems.add("La date est dans le passé");
        else if (date.isAfter(today.plusYears(1))) problems.add("La date est à plus d'un an");
        if (assignee == null || !knownPeople.contains(assignee)) problems.add("Personne inconnue");
        if (kind == Kind.UNAVAILABILITY) {
            if (start == null || end == null) problems.add("Heures de début et de fin nécessaires");
            else if (!end.isAfter(start)) problems.add("L'heure de fin doit suivre l'heure de début");
        }
        return problems;
    }
}
