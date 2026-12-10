package dev.cockpit.api.calendar.adapter.out.jdbc;

import dev.cockpit.api.calendar.domain.CalendarEvent;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class CalendarStore {

    public record Row(String owner, String uid, String summary, Instant start, Instant end, boolean allDay) {}

    private final JdbcClient jdbc;

    public CalendarStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void upsert(CalendarEvent e) {
        jdbc.sql("""
                insert into calendar_entries (owner, uid, summary, starts_at, ends_at, all_day)
                values (:owner, :uid, :summary, :start, :end, :allDay)
                on conflict (owner, uid) do update
                  set summary = excluded.summary, starts_at = excluded.starts_at,
                      ends_at = excluded.ends_at, all_day = excluded.all_day
                """)
                .param("owner", e.owner()).param("uid", e.uid()).param("summary", e.summary())
                .param("start", Timestamp.from(e.start())).param("end", Timestamp.from(e.end()))
                .param("allDay", e.allDay())
                .update();
    }

    public List<Row> between(Instant from, Instant to) {
        return jdbc.sql("""
                select owner, uid, summary, starts_at, ends_at, all_day from calendar_entries
                where starts_at < :to and ends_at > :from order by starts_at
                """)
                .param("from", Timestamp.from(from)).param("to", Timestamp.from(to))
                .query((rs, n) -> new Row(rs.getString("owner"), rs.getString("uid"), rs.getString("summary"),
                        rs.getTimestamp("starts_at").toInstant(), rs.getTimestamp("ends_at").toInstant(), rs.getBoolean("all_day")))
                .list();
    }
}