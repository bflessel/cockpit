package dev.cockpit.api.planning.adapter.out.jdbc;

import dev.cockpit.api.planning.application.port.ConflictStore;
import dev.cockpit.api.planning.domain.Conflicts;
import dev.cockpit.api.planning.domain.DayConflict;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;

@Repository
class JdbcConflictStore implements ConflictStore {

    private final JdbcClient jdbc;

    JdbcConflictStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void replaceConflictsOfDay(LocalDate day, List<Conflicts.Conflict> conflicts) {
        jdbc.sql("delete from conflicts where day = :day").param("day", day).update();
        for (Conflicts.Conflict c : conflicts) {
            jdbc.sql("insert into conflicts (day, rule, message, starts_at, ends_at) values (:day, :rule, :message, :start, :end)")
                    .param("day", day).param("rule", c.rule()).param("message", c.message())
                    .param("start", Timestamp.from(c.start())).param("end", Timestamp.from(c.end()))
                    .update();
        }
    }

    @Override
    public List<DayConflict> between(LocalDate from, LocalDate toExclusive) {
        return jdbc.sql("select day, rule, message, starts_at, ends_at from conflicts where day >= :from and day < :to order by starts_at")
                .param("from", from).param("to", toExclusive)
                .query((rs, n) -> new DayConflict(rs.getObject("day", LocalDate.class), rs.getString("rule"), rs.getString("message"),
                        rs.getTimestamp("starts_at").toInstant(), rs.getTimestamp("ends_at").toInstant()))
                .list();
    }
}
