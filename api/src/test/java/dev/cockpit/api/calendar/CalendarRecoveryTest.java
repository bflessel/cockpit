package dev.cockpit.api.calendar;

import dev.cockpit.api.IntegrationTest;
import dev.cockpit.api.calendar.application.CalendarImporter;
import dev.cockpit.api.calendar.application.port.CalendarStore;
import dev.cockpit.api.calendar.application.port.FeedFetcher;
import dev.cockpit.api.calendar.domain.CalendarEntryChanged;
import dev.cockpit.api.calendar.domain.CalendarEvent;
import dev.cockpit.api.calendar.domain.IcsParser;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "cockpit.calendars[0].owner=toi", "cockpit.calendars[0].url=http://agenda/en-panne",
        "cockpit.calendars[1].owner=elle", "cockpit.calendars[1].url=http://agenda/ok"})
class CalendarRecoveryTest extends IntegrationTest {

    private static final Duration PATIENCE = Duration.ofSeconds(20);

    @Autowired KafkaTemplate<String, String> template;
    @Autowired JdbcClient jdbc;
    @Autowired JsonMapper json;
    @Autowired CalendarImporter importer;

    @MockitoSpyBean CalendarStore realStoreThatCanBeMadeToFail;
    @MockitoBean FeedFetcher fetcherWithoutNetwork;

    @Test
    void recoversAfterATransientDatabaseFailure() {
        CalendarEntryChanged event = event("toi", "Dentiste");
        doThrow(new IllegalStateException("database unavailable"))
                .doThrow(new IllegalStateException("database unavailable"))
                .doCallRealMethod()
                .when(realStoreThatCanBeMadeToFail).upsertIfChanged(any());

        template.send(CalendarEvent.TOPIC, "toi", json.writeValueAsString(event)).join();

        await().atMost(PATIENCE).untilAsserted(() -> assertThat(rows(event.uid())).isEqualTo(1));
        int twoFailuresThenSuccess = 3;
        verify(realStoreThatCanBeMadeToFail, times(twoFailuresThenSuccess)).upsertIfChanged(any());
    }

    @Test
    void unreadableMessageIsSetAsideWithoutBlockingTheNextOnes() {
        String marker = "unreadable-" + UUID.randomUUID();
        CalendarEntryChanged next = event("elle", "Cinéma");

        template.send(CalendarEvent.TOPIC, "elle", marker).join();
        template.send(CalendarEvent.TOPIC, "elle", json.writeValueAsString(next)).join();

        assertThat(reachesDeadLetterTopic(marker, PATIENCE)).isTrue();
        await().atMost(PATIENCE).untilAsserted(() -> assertThat(rows(next.uid())).isEqualTo(1));
    }

    @Test
    void unreachableCalendarDoesNotPreventImportingTheOther() throws Exception {
        String uid = "evt-" + UUID.randomUUID();
        when(fetcherWithoutNetwork.fetch(contains("en-panne"))).thenThrow(new IllegalStateException("timeout"));
        when(fetcherWithoutNetwork.fetch(contains("ok"))).thenReturn(ics(uid));

        importer.importAll();

        await().atMost(PATIENCE).untilAsserted(() -> assertThat(rows(uid)).isEqualTo(1));
    }

    private static CalendarEntryChanged event(String owner, String summary) {
        Instant start = Instant.now().plus(Duration.ofDays(2));
        return CalendarEntryChanged.of(owner, new IcsParser.Entry("evt-" + UUID.randomUUID(), summary, start, start.plusSeconds(3600), false));
    }

    private static String ics(String uid) {
        String day = LocalDate.now().plusDays(3).toString().replace("-", "");
        return String.join("\n", "BEGIN:VCALENDAR", "BEGIN:VEVENT", "UID:" + uid,
                "DTSTART:" + day + "T170000Z", "DTEND:" + day + "T180000Z", "SUMMARY:Sport", "END:VEVENT", "END:VCALENDAR");
    }

    private int rows(String uid) {
        return jdbc.sql("select count(*) from calendar_entries where uid = :uid").param("uid", uid).query(Integer.class).single();
    }

    private boolean reachesDeadLetterTopic(String marker, Duration wait) {
        Map<String, Object> config = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        long deadline = System.nanoTime() + wait.toNanos();
        try (var consumer = new KafkaConsumer<String, String>(config)) {
            consumer.subscribe(List.of(CalendarEvent.TOPIC + ".dlt"));
            while (System.nanoTime() < deadline) {
                for (var record : consumer.poll(Duration.ofMillis(300))) {
                    if (record.value() != null && record.value().contains(marker)) return true;
                }
            }
        }
        return false;
    }
}
