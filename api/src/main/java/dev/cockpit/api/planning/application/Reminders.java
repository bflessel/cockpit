package dev.cockpit.api.planning.application;

import dev.cockpit.api.calendar.adapter.out.jdbc.CalendarStore;
import dev.cockpit.api.live.LiveHub;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Component
public class Reminders {

    public record Reminder(UUID eventId, String message) {}
    public record Notification(String message, Instant createdAt) {}

    public static final String TOPIC = "cockpit.reminders";
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("Europe/Paris"));

    private final CalendarStore calendar;
    private final KafkaTemplate<String, String> kafka;
    private final JdbcClient jdbc;
    private final LiveHub live;
    private final JsonMapper json;

    public Reminders(CalendarStore calendar, KafkaTemplate<String, String> kafka, JdbcClient jdbc, LiveHub live, JsonMapper json) {
        this.calendar = calendar;
        this.kafka = kafka;
        this.jdbc = jdbc;
        this.live = live;
        this.json = json;
    }

    /** Publie un rappel pour chaque rendez-vous qui commence dans l'heure. Republie le même à chaque passage. */
    @Scheduled(fixedDelay = 60_000)
    public void publishDue() {
        Instant now = Instant.now();
        for (CalendarStore.Row entry : calendar.between(now, now.plus(Duration.ofMinutes(60)))) {
            if (entry.allDay() || entry.start().isBefore(now)) continue;
            // Même rendez-vous, même date : même identifiant. C'est ce qui empêche le doublon.
            UUID id = UUID.nameUUIDFromBytes(("rappel|" + entry.owner() + "|" + entry.uid() + "|" + entry.start())
                    .getBytes(StandardCharsets.UTF_8));
            String message = entry.owner() + " : « " + entry.summary() + " » à " + HOUR.format(entry.start());
            kafka.send(TOPIC, entry.owner(), json.writeValueAsString(new Reminder(id, message)));
        }
    }

    @KafkaListener(id = "reminders", topics = TOPIC)
    void on(String payload) {
        Reminder reminder = json.readValue(payload, Reminder.class);
        int inserted = jdbc.sql("insert into notifications (event_id, message) values (:id, :message) on conflict (event_id) do nothing")
                .param("id", reminder.eventId()).param("message", reminder.message()).update();
        if (inserted == 1) live.broadcast("notifications");
    }

    public List<Notification> latest() {
        return jdbc.sql("select message, created_at from notifications order by created_at desc limit 20")
                .query((rs, n) -> new Notification(rs.getString("message"), rs.getTimestamp("created_at").toInstant()))
                .list();
    }
}