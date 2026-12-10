package dev.cockpit.api.planning.adapter.out.jdbc;

import dev.cockpit.api.planning.application.port.NotificationStore;
import dev.cockpit.api.planning.domain.Notification;
import dev.cockpit.api.planning.domain.Reminder;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
class JdbcNotificationStore implements NotificationStore {

    private final JdbcClient jdbc;

    JdbcNotificationStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean saveIfNew(Reminder reminder) {
        return jdbc.sql("insert into notifications (event_id, message) values (:id, :message) on conflict (event_id) do nothing")
                .param("id", reminder.eventId()).param("message", reminder.message()).update() == 1;
    }

    @Override
    public List<Notification> latest() {
        return jdbc.sql("select message, created_at from notifications order by created_at desc limit 20")
                .query((rs, n) -> new Notification(rs.getString("message"), rs.getTimestamp("created_at").toInstant()))
                .list();
    }
}
