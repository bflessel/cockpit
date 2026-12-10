package dev.cockpit.api.calendar;

import dev.cockpit.api.IntegrationTest;
import dev.cockpit.api.calendar.domain.CalendarEntryChanged;
import dev.cockpit.api.calendar.domain.CalendarEvent;
import dev.cockpit.api.calendar.domain.CalendarFeedSynced;
import dev.cockpit.api.calendar.domain.IcsParser;
import dev.cockpit.api.planning.application.PlanningCommands;
import dev.cockpit.api.shared.Zones;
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

    private static final Duration PATIENCE = Duration.ofSeconds(20);

    @Autowired KafkaTemplate<String, String> template;
    @Autowired JdbcClient jdbc;
    @Autowired JsonMapper json;
    @Autowired PlanningCommands planning;

    @Test
    void entryDeletedFromTheSourceCalendarDisappears() {
        String owner = "owner-" + UUID.randomUUID();
        Instant start = Instant.now().plus(Duration.ofDays(2));
        String kept = "kept-" + UUID.randomUUID(), removed = "removed-" + UUID.randomUUID();
        send(owner, kept, start);
        send(owner, removed, start);
        await().atMost(PATIENCE).untilAsserted(() -> assertThat(rows(owner)).isEqualTo(2));

        sync(owner, List.of(kept));

        await().atMost(PATIENCE).untilAsserted(() -> assertThat(uids(owner)).containsExactly(kept));
    }

    @Test
    void emptyFeedInTheWindowDeletesEverything() {
        String owner = "owner-" + UUID.randomUUID();
        send(owner, "only-" + UUID.randomUUID(), Instant.now().plus(Duration.ofDays(3)));
        await().atMost(PATIENCE).untilAsserted(() -> assertThat(rows(owner)).isEqualTo(1));

        sync(owner, List.of());

        await().atMost(PATIENCE).untilAsserted(() -> assertThat(rows(owner)).isZero());
    }

    @Test
    void movedEntryReleasesTheConflictOfItsFormerDay() {
        LocalDate day = LocalDate.now().plusDays(4);
        planning.addUnavailability("toi", day, LocalTime.of(10, 0), LocalTime.of(11, 0));
        await().atMost(PATIENCE).untilAsserted(() ->
                assertThat(jdbc.sql("select count(*) from unavailability where person = 'toi' and starts_at::date = :day")
                        .param("day", day).query(Integer.class).single()).isPositive());

        String uid = "moved-" + UUID.randomUUID();
        Instant tenThirty = day.atTime(10, 30).atZone(Zones.PARIS).toInstant();
        send("toi", uid, tenThirty);
        await().atMost(PATIENCE).untilAsserted(() -> assertThat(agendaConflicts(day)).isPositive());

        Instant sameEntryNextDay = tenThirty.plus(Duration.ofDays(1));
        send("toi", uid, sameEntryNextDay);

        await().atMost(PATIENCE).untilAsserted(() -> assertThat(agendaConflicts(day)).isZero());
    }

    private void send(String owner, String uid, Instant start) {
        var event = CalendarEntryChanged.of(owner, new IcsParser.Entry(uid, "Rendez-vous", start, start.plusSeconds(3600), false));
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
