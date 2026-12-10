package dev.cockpit.api.planning.application;

import dev.cockpit.api.calendar.adapter.out.jdbc.CalendarStore;
import dev.cockpit.api.planning.domain.Conflicts;
import dev.cockpit.api.planning.domain.Slots;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class ConflictService {

    public record Row(LocalDate day, String rule, String message, Instant start, Instant end) {}

    private final JdbcClient jdbc;
    private final CalendarStore calendar;

    public ConflictService(JdbcClient jdbc, CalendarStore calendar) {
        this.jdbc = jdbc;
        this.calendar = calendar;
    }

    /** Recalcule tous les conflits d'une journée. Rejouable sans effet de bord. */
    @Transactional
    public void refresh(LocalDate day) {
        Instant from = day.atStartOfDay(PlanningCommands.ZONE).toInstant();
        Instant to = day.plusDays(1).atStartOfDay(PlanningCommands.ZONE).toInstant();

        List<Conflicts.Slot> slots = new ArrayList<>(jdbc.sql("""
                select person, starts_at, ends_at from unavailability
                where starts_at < :to and ends_at > :from
                """)
                .param("from", Timestamp.from(from)).param("to", Timestamp.from(to))
                .query((rs, n) -> new Conflicts.Slot(rs.getString("person"), "INDISPO", "",
                        rs.getTimestamp("starts_at").toInstant(), rs.getTimestamp("ends_at").toInstant()))
                .list());
        calendar.between(from, to).stream()
                .filter(e -> !e.allDay())
                .forEach(e -> slots.add(new Conflicts.Slot(e.owner(), "AGENDA", e.summary(), e.start(), e.end())));

        int atHome = jdbc.sql("select count(*) from presence where day = :day and place = 'MAISON'")
                .param("day", day).query(Integer.class).single();

        jdbc.sql("delete from conflicts where day = :day").param("day", day).update();
        for (Conflicts.Conflict c : Conflicts.detect(slots, atHome >= 2)) {
            jdbc.sql("insert into conflicts (day, rule, message, starts_at, ends_at) values (:day, :rule, :message, :start, :end)")
                    .param("day", day).param("rule", c.rule()).param("message", c.message())
                    .param("start", Timestamp.from(c.start())).param("end", Timestamp.from(c.end()))
                    .update();
        }
    }

    /** Recalcule chaque journée touchée par la plage [start, end[ : un rendez-vous peut passer minuit. */
    @Transactional
    public void refresh(Instant start, Instant end) {
        LocalDate first = start.atZone(PlanningCommands.ZONE).toLocalDate();
        LocalDate last = end.minusNanos(1).atZone(PlanningCommands.ZONE).toLocalDate();
        if (last.isBefore(first)) last = first;
        if (last.isAfter(first.plusDays(31))) last = first.plusDays(31);        // garde-fou : jamais plus d'un mois
        for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
            refresh(day);
        }
    }

    @Transactional(readOnly = true)
    public List<Row> between(LocalDate from, LocalDate to) {
        return jdbc.sql("select day, rule, message, starts_at, ends_at from conflicts where day >= :from and day < :to order by starts_at")
                .param("from", from).param("to", to)
                .query((rs, n) -> new Row(rs.getObject("day", LocalDate.class), rs.getString("rule"), rs.getString("message"),
                        rs.getTimestamp("starts_at").toInstant(), rs.getTimestamp("ends_at").toInstant()))
                .list();
    }

    /**
     * Toutes les plages occupées des deux personnes : indisponibilités et rendez-vous d'agenda.
     * Les journées entières (anniversaire, férié, vacances) n'occupent pas un créneau : elles sont ignorées,
     * comme dans la détection des conflits.
     */
    @Transactional(readOnly = true)
    public List<Slots.Interval> busy(Instant from, Instant to) {
        List<Slots.Interval> busy = new ArrayList<>(jdbc.sql("""
                select starts_at, ends_at from unavailability where starts_at < :to and ends_at > :from
                """)
                .param("from", Timestamp.from(from)).param("to", Timestamp.from(to))
                .query((rs, n) -> new Slots.Interval(rs.getTimestamp("starts_at").toInstant(), rs.getTimestamp("ends_at").toInstant()))
                .list());
        calendar.between(from, to).stream()
                .filter(e -> !e.allDay())
                .forEach(e -> busy.add(new Slots.Interval(e.start(), e.end())));
        return busy;
    }
}