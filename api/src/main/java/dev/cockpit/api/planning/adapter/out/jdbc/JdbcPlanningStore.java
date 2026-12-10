package dev.cockpit.api.planning.adapter.out.jdbc;

import dev.cockpit.api.planning.application.port.PlanningStore;
import dev.cockpit.api.planning.domain.PresenceSet;
import dev.cockpit.api.planning.domain.Unavailability;
import dev.cockpit.api.planning.domain.UnavailabilityAdded;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
class JdbcPlanningStore implements PlanningStore {

    private final JdbcClient jdbc;

    JdbcPlanningStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean markProcessedIfNew(UUID eventId) {
        return jdbc.sql("insert into processed_events (event_id) values (:id) on conflict (event_id) do nothing")
                .param("id", eventId).update() == 1;
    }

    @Override
    public void setPresence(PresenceSet presence) {
        jdbc.sql("""
                insert into presence (day, person, place) values (:day, :person, :place)
                on conflict (day, person) do update set place = excluded.place
                """)
                .param("day", presence.day()).param("person", presence.person()).param("place", presence.place())
                .update();
    }

    @Override
    public void addUnavailability(UnavailabilityAdded u) {
        jdbc.sql("""
                insert into unavailability (id, person, starts_at, ends_at) values (:id, :person, :start, :end)
                on conflict (id) do nothing
                """)
                .param("id", u.unavailabilityId()).param("person", u.person())
                .param("start", Timestamp.from(u.start())).param("end", Timestamp.from(u.end()))
                .update();
    }

    @Override
    public List<Unavailability> unavailabilitiesOverlapping(Instant from, Instant to) {
        return jdbc.sql("""
                select person, starts_at, ends_at from unavailability
                where starts_at < :to and ends_at > :from
                """)
                .param("from", Timestamp.from(from)).param("to", Timestamp.from(to))
                .query((rs, n) -> new Unavailability(rs.getString("person"),
                        rs.getTimestamp("starts_at").toInstant(), rs.getTimestamp("ends_at").toInstant()))
                .list();
    }

    @Override
    public int peopleAtHome(LocalDate day) {
        return jdbc.sql("select count(*) from presence where day = :day and place = :atHome")
                .param("day", day).param("atHome", PresenceSet.AT_HOME)
                .query(Integer.class).single();
    }
}
