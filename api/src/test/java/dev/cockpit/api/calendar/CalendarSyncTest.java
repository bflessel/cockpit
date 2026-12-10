package dev.cockpit.api.calendar;

import dev.cockpit.api.IntegrationTest;
import dev.cockpit.api.calendar.domain.CalendarEvent;
import dev.cockpit.api.calendar.domain.CalendarFeedSynced;
import dev.cockpit.api.calendar.domain.IcsParser;
import dev.cockpit.api.planning.application.PlanningCommands;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class CalendarSyncTest extends IntegrationTest {

    @Autowired KafkaTemplate<String, String> template;
    @Autowired JdbcClient jdbc;
    @Autowired JsonMapper json;
    @Autowired PlanningCommands planning;

    @Test
    void unRendezVousSupprimeDeLAgendaDOrigineDisparait() {
        String owner = "proprio-" + UUID.randomUUID();
        Instant start = Instant.now().plus(Duration.ofDays(2));
        String kept = "garde-" + UUID.randomUUID(), removed = "parti-" + UUID.randomUUID();
        send(owner, kept, start);
        send(owner, removed, start);
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(rows(owner)).isEqualTo(2));

        sync(owner, List.of(kept));

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(uids(owner)).containsExactly(kept));
    }

    @Test
    void unAgendaVideDansLaFenetreSupprimeTout() {
        String owner = "proprio-" + UUID.randomUUID();
        send(owner, "seul-" + UUID.randomUUID(), Instant.now().plus(Duration.ofDays(3)));
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(rows(owner)).isEqualTo(1));

        sync(owner, List.of());

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(rows(owner)).isZero());
    }

    @Test
    void unRendezVousDeplaceLibereLeConflitDeSonAncienJour() {
        LocalDate day = LocalDate.now().plusDays(4);
        planning.addUnavailability("toi", day, LocalTime.of(10, 0), LocalTime.of(11, 0));
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(jdbc.sql("select count(*) from unavailability where person = 'toi' and starts_at::date = :day")
                        .param("day", day).query(Integer.class).single()).isPositive());

        String uid = "deplace-" + UUID.randomUUID();
        Instant tenThirty = day.atTime(10, 30).atZone(PlanningCommands.ZONE).toInstant();
        send("toi", uid, tenThirty);
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(agendaConflicts(day)).isPositive());

        send("toi", uid, tenThirty.plus(Duration.ofDays(1)));                 // même rendez-vous, le lendemain

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(agendaConflicts(day)).isZero());
    }

    // ---------- outils ----------

    private void send(String owner, String uid, Instant start) {
        var event = CalendarEvent.of(owner, new IcsParser.Entry(uid, "Rendez-vous", start, start.plusSeconds(3600), false));
        template.send(CalendarEvent.TOPIC, owner, json.writeValueAsString(event)).join();
    }

    private void sync(String owner, List<String> uids) {
        var sync = CalendarFeedSynced.of(owner, Instant.now().minus(Duration.ofDays(1)), Instant.now().plus(Duration.ofDays(28)), uids);
        template.send(CalendarEvent.TOPIC, owner, json.writeValueAsString(sync)).join();
    }

    private int rows(String owner) {
        return jdbc.sql("select count(*) from calendar_entries where owner = :owner").param("owner", owner).query(Integer.class).single();
    }

    private List<String> uids(String owner) {
        return jdbc.sql("select uid from calendar_entries where owner = :owner").param("owner", owner).query(String.class).list();
    }

    private int agendaConflicts(LocalDate day) {
        return jdbc.sql("select count(*) from conflicts where day = :day and rule = 'AGENDA' and message like '%Rendez-vous%'")
                .param("day", day).query(Integer.class).single();
    }
}
