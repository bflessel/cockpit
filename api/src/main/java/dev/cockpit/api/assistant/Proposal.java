package dev.cockpit.api.assistant;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Ce que le modèle doit renvoyer à partir d'une phrase. Tous les champs peuvent être absents :
 * c'est le code, pas le modèle, qui décide si la proposition est acceptable.
 */
public record Proposal(Kind kind, String title, LocalDate date, LocalTime start, LocalTime end,
                       String assignee, boolean understood) {

    public enum Kind { TACHE, INDISPONIBILITE }

    /** Renvoie la liste des problèmes. Liste vide : la proposition peut être montrée à l'utilisateur. */
    public List<String> problems(LocalDate today, Set<String> knownPeople) {
        List<String> problems = new ArrayList<>();
        if (!understood || kind == null) {
            problems.add("Je n'ai pas compris. Reformule avec quoi, quand et qui.");
            return problems;
        }
        if (title == null || title.isBlank() || title.length() > 120) problems.add("Titre manquant ou trop long");
        if (date == null) problems.add("Date manquante");
        else if (date.isBefore(today)) problems.add("La date est dans le passé");
        else if (date.isAfter(today.plusYears(1))) problems.add("La date est à plus d'un an");
        if (assignee == null || !knownPeople.contains(assignee)) problems.add("Personne inconnue");
        if (kind == Kind.INDISPONIBILITE) {
            if (start == null || end == null) problems.add("Heures de début et de fin nécessaires");
            else if (!end.isAfter(start)) problems.add("L'heure de fin doit suivre l'heure de début");
        }
        return problems;
    }
}