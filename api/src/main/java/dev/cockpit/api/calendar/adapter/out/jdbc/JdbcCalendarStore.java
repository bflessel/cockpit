package dev.cockpit.api.calendar.adapter.out.jdbc;

import dev.cockpit.api.calendar.application.port.CalendarStore;
import dev.cockpit.api.calendar.domain.CalendarEntry;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
class JdbcCalendarStore implements CalendarStore {

    private final JdbcClient jdbc;

    JdbcCalendarStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<CalendarEntry> find(String owner, String uid) {
        return jdbc.sql("select owner, uid, summary, starts_at, ends_at, all_day from calendar_entries where owner = :owner and uid = :uid")
                .param("owner", owner).param("uid", uid)
                .query(JdbcCalendarStore::entry).optional();
    }

    @Override
    public boolean upsertIfChanged(CalendarEntry e) {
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

    @Override
    public List<CalendarEntry> deleteEntriesMissingFromFeed(String owner, Instant from, Instant to, List<String> uidsToKeep) {
        String exceptKept = uidsToKeep.isEmpty() ? "" : " and uid not in (:keep)";
        var spec = jdbc.sql("""
                delete from calendar_entries
                where owner = :owner and ends_at >= :from and starts_at <= :to""" + exceptKept + """

                returning owner, uid, summary, starts_at, ends_at, all_day
                """)
                .param("owner", owner).param("from", Timestamp.from(from)).param("to", Timestamp.from(to));
        if (!uidsToKeep.isEmpty()) spec = spec.param("keep", uidsToKeep);
        return spec.query(JdbcCalendarStore::entry).list();
    }

    @Override
    public List<CalendarEntry> between(Instant from, Instant to) {
        return jdbc.sql("""
                select owner, uid, summary, starts_at, ends_at, all_day from calendar_entries
                where starts_at < :to and ends_at > :from order by starts_at
                """)
                .param("from", Timestamp.from(from)).param("to", Timestamp.from(to))
                .query(JdbcCalendarStore::entry)
                .list();
    }

    private static CalendarEntry entry(ResultSet rs, int rowNumber) throws SQLException {
        return new CalendarEntry(rs.getString("owner"), rs.getString("uid"), rs.getString("summary"),
                rs.getTimestamp("starts_at").toInstant(), rs.getTimestamp("ends_at").toInstant(), rs.getBoolean("all_day"));
    }
}
