package dev.cockpit.api.assistant;

import dev.cockpit.api.calendar.adapter.out.jdbc.CalendarStore;
import dev.cockpit.api.planning.application.ConflictService;
import dev.cockpit.api.planning.domain.Slots;
import dev.cockpit.api.tasks.application.TaskProjection;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Les seules actions possibles pour le modèle. Toutes en lecture. Une instance par question. */
public class CockpitTools {

    /** Un élément trouvé : c'est ce que le modèle reçoit, et ce qui sera affiché comme source. */
    public record Found(String kind, String who, String what, String when) {}

    private static final ZoneId ZONE = ZoneId.of("Europe/Paris");
    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("EEEE d MMMM HH:mm", Locale.FRENCH).withZone(ZONE);

    private final CalendarStore calendar;
    private final TaskProjection tasks;
    private final ConflictService planning;
    private final List<Found> found = new ArrayList<>();
    private int calls = 0;

    public CockpitTools(CalendarStore calendar, TaskProjection tasks, ConflictService planning) {
        this.calendar = calendar;
        this.tasks = tasks;
        this.planning = planning;
    }

    /** Nombre d'outils appelés pour cette question. Zéro : le modèle a répondu de mémoire. */
    public int calls() {
        return calls;
    }

    public List<Found> found() {
        return found;
    }

    @Tool(description = "Liste les rendez-vous des agendas du couple entre deux dates incluses. À utiliser pour toute question sur ce qui est prévu.")
    public List<Found> rendezVous(
            @ToolParam(description = "Premier jour, au format AAAA-MM-JJ") String from,
            @ToolParam(description = "Dernier jour, au format AAAA-MM-JJ") String to) {
        calls++;
        Instant[] range = range(from, to);
        List<Found> result = calendar.between(range[0], range[1]).stream()
                .map(e -> new Found("Rendez-vous", e.owner(), e.summary(), WHEN.format(e.start())))
                .toList();
        found.addAll(result);
        return result;
    }

    @Tool(description = "Liste les tâches du couple qui restent à faire, avec leur responsable et leur échéance.")
    public List<Found> tachesAFaire() {
        calls++;
        List<Found> result = tasks.findAll().stream()
                .filter(t -> !t.done())
                .map(t -> new Found("Tâche", t.assignee(), t.title(), t.dueDate() == null ? "sans échéance" : t.dueDate().toString()))
                .toList();
        found.addAll(result);
        return result;
    }

    @Tool(description = "Cherche les soirées où les deux personnes sont libres, entre deux dates incluses. Une soirée va de 18h30 à 23h.")
    public List<Found> soireesLibres(
            @ToolParam(description = "Premier jour, au format AAAA-MM-JJ") String from,
            @ToolParam(description = "Dernier jour, au format AAAA-MM-JJ") String to,
            @ToolParam(description = "Durée minimale souhaitée, en minutes") int minutes) {
        LocalDate first = LocalDate.parse(from);
        LocalDate last = LocalDate.parse(to).isAfter(first.plusDays(30)) ? first.plusDays(30) : LocalDate.parse(to);
        calls++;
        List<Found> result = new ArrayList<>();
        for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
            var evening = new Slots.Interval(day.atTime(18, 30).atZone(ZONE).toInstant(), day.atTime(23, 0).atZone(ZONE).toInstant());
            for (Slots.Interval free : Slots.free(planning.busy(evening.start(), evening.end()), evening, Duration.ofMinutes(Math.max(30, minutes)))) {
                result.add(new Found("Créneau libre", "vous deux", "soirée libre", WHEN.format(free.start()) + " jusqu'à "
                        + DateTimeFormatter.ofPattern("HH:mm").withZone(ZONE).format(free.end())));
            }
        }
        found.addAll(result);
        return result;
    }

    private static Instant[] range(String from, String to) {
        LocalDate first = LocalDate.parse(from);
        LocalDate last = LocalDate.parse(to);
        if (last.isBefore(first)) last = first;
        if (last.isAfter(first.plusDays(30))) last = first.plusDays(30);        // jamais plus d'un mois d'un coup
        return new Instant[]{first.atStartOfDay(ZONE).toInstant(), last.plusDays(1).atStartOfDay(ZONE).toInstant()};
    }
}