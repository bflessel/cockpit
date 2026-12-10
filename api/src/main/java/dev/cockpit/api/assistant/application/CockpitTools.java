package dev.cockpit.api.assistant.application;

import dev.cockpit.api.calendar.application.CalendarQueries;
import dev.cockpit.api.planning.application.ConflictService;
import dev.cockpit.api.planning.domain.Slots;
import dev.cockpit.api.shared.Zones;
import dev.cockpit.api.tasks.application.TaskProjection;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CockpitTools {

    public record Found(String kind, String who, String what, String when) {}

    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("EEEE d MMMM HH:mm", Locale.FRENCH).withZone(Zones.PARIS);
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm").withZone(Zones.PARIS);
    private static final int MAX_DAYS_PER_SEARCH = 30;
    private static final int MIN_FREE_SLOT_MINUTES = 30;
    private static final LocalTime EVENING_START = LocalTime.of(18, 30);
    private static final LocalTime EVENING_END = LocalTime.of(23, 0);

    private final CalendarQueries calendar;
    private final TaskProjection tasks;
    private final ConflictService planning;
    private final List<Found> found = new ArrayList<>();
    private int calls = 0;

    public CockpitTools(CalendarQueries calendar, TaskProjection tasks, ConflictService planning) {
        this.calendar = calendar;
        this.tasks = tasks;
        this.planning = planning;
    }

    public int calls() {
        return calls;
    }

    public List<Found> found() {
        return found;
    }

    @Tool(description = "Lists the couple's calendar appointments between two dates, inclusive. Use it for any question about what is planned.")
    public List<Found> appointments(
            @ToolParam(description = "First day, formatted YYYY-MM-DD") String from,
            @ToolParam(description = "Last day, formatted YYYY-MM-DD") String to) {
        calls++;
        LocalDate first = LocalDate.parse(from);
        LocalDate last = atMostOneMonthAfter(first, LocalDate.parse(to));
        if (last.isBefore(first)) last = first;
        Instant start = first.atStartOfDay(Zones.PARIS).toInstant();
        Instant endExclusive = last.plusDays(1).atStartOfDay(Zones.PARIS).toInstant();
        List<Found> result = calendar.between(start, endExclusive).stream()
                .map(e -> new Found("Rendez-vous", e.owner(), e.summary(), WHEN.format(e.start())))
                .toList();
        found.addAll(result);
        return result;
    }

    @Tool(description = "Lists the couple's tasks still to do, with who is responsible and the due date.")
    public List<Found> openTasks() {
        calls++;
        List<Found> result = tasks.findAll().stream()
                .filter(t -> !t.done())
                .map(t -> new Found("Tâche", t.assignee(), t.title(), t.dueDate() == null ? "sans échéance" : t.dueDate().toString()))
                .toList();
        found.addAll(result);
        return result;
    }

    @Tool(description = "Finds the evenings when both people are free, between two dates inclusive. An evening runs from 6:30 pm to 11 pm.")
    public List<Found> freeEvenings(
            @ToolParam(description = "First day, formatted YYYY-MM-DD") String from,
            @ToolParam(description = "Last day, formatted YYYY-MM-DD") String to,
            @ToolParam(description = "Minimum wanted duration, in minutes") int minutes) {
        LocalDate first = LocalDate.parse(from);
        LocalDate last = atMostOneMonthAfter(first, LocalDate.parse(to));
        calls++;
        Duration minimum = Duration.ofMinutes(Math.max(MIN_FREE_SLOT_MINUTES, minutes));
        List<Found> result = new ArrayList<>();
        for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
            var evening = new Slots.Interval(day.atTime(EVENING_START).atZone(Zones.PARIS).toInstant(),
                    day.atTime(EVENING_END).atZone(Zones.PARIS).toInstant());
            for (Slots.Interval free : Slots.free(planning.busy(evening.start(), evening.end()), evening, minimum)) {
                result.add(new Found("Créneau libre", "vous deux", "soirée libre",
                        WHEN.format(free.start()) + " jusqu'à " + HOUR.format(free.end())));
            }
        }
        found.addAll(result);
        return result;
    }

    private static LocalDate atMostOneMonthAfter(LocalDate first, LocalDate last) {
        return last.isAfter(first.plusDays(MAX_DAYS_PER_SEARCH)) ? first.plusDays(MAX_DAYS_PER_SEARCH) : last;
    }
}
