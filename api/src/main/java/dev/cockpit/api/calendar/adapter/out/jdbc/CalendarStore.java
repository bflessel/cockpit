package dev.cockpit.api.calendar.adapter.out.jdbc;

import dev.cockpit.api.calendar.domain.CalendarEvent;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class CalendarStore {

    public record Row(String owner, String uid, String summary, Instant start, Instant end, boolean allDay) {}

    private final JdbcClient jdbc;

    public CalendarStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Row> find(String owner, String uid) {
        return jdbc.sql("select owner, uid, summary, starts_at, ends_at, all_day from calendar_entries where owner = :owner and uid = :uid")
                .param("owner", owner).param("uid", uid)
                .query(CalendarStore::row).optional();
    }

    /** Écrit le rendez-vous. Renvoie false s'il était déjà là à l'identique : rien n'a changé. */
    public boolean upsert(CalendarEvent e) {
        return jdbc.sql("""
                insert into calendar_entries (owner, uid, summary, starts_at, ends_at, all_day)
                values (:owner, :uid, :summary, :start, :end, :allDay)
                on conflict (owner, uid) do update
                  set summary = excluded.summary, starts_at = excluded.starts_at,
                      ends_at = excluded.ends_at, all_day = excluded.all_day
                  where (calendar_entries.summary, calendar_entries.starts_at, calendar_entries.ends_at, calendar_entries.all_day)
                        is distinct from (excluded.summary, excluded.starts_at, excluded.ends_at, excluded.all_day)
                """)
                .param("owner", e.owner()).param("uid", e.uid()).param("summary", e.summary())
                .param("start", Timestamp.from(e.start())).param("end", Timestamp.from(e.end()))
                .param("allDay", e.allDay())
                .update() == 1;
    }

    /** Supprime les rendez-vous de la fenêtre qui ne sont plus dans l'agenda d'origine. Renvoie ceux supprimés. */
    public List<Row> deleteMissing(String owner, Instant from, Instant to, List<String> keep) {
        String notKept = keep.isEmpty() ? "" : " and uid not in (:keep)";
        var spec = jdbc.sql("""
                delete from calendar_entries
                where owner = :owner and ends_at >= :from and starts_at <= :to""" + notKept + """

                returning owner, uid, summary, starts_at, ends_at, all_day
                """)
                .param("owner", owner).param("from", Timestamp.from(from)).param("to", Timestamp.from(to));
        if (!keep.isEmpty()) spec = spec.param("keep", keep);
        return spec.query(CalendarStore::row).list();
    }

    public List<Row> between(Instant from, Instant to) {
        return jdbc.sql("""
                select owner, uid, summary, starts_at, ends_at, all_day from calendar_entries
                where starts_at < :to and ends_at > :from order by starts_at
                """)
                .param("from", Timestamp.from(from)).param("to", Timestamp.from(to))
                .query(CalendarStore::row)
                .list();
    }

    private static Row row(java.sql.ResultSet rs, int n) throws java.sql.SQLException {
        return new Row(rs.getString("owner"), rs.getString("uid"), rs.getString("summary"),
                rs.getTimestamp("starts_at").toInstant(), rs.getTimestamp("ends_at").toInstant(), rs.getBoolean("all_day"));
    }
}
