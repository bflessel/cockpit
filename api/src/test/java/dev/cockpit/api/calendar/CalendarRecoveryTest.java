package dev.cockpit.api.calendar;

import dev.cockpit.api.calendar.adapter.out.http.FeedFetcher;
import dev.cockpit.api.calendar.adapter.out.jdbc.CalendarStore;
import dev.cockpit.api.calendar.application.CalendarImporter;
import dev.cockpit.api.calendar.domain.CalendarEvent;
import dev.cockpit.api.calendar.domain.IcsParser;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "cockpit.calendars[0].owner=toi", "cockpit.calendars[0].url=http://agenda/en-panne",
        "cockpit.calendars[1].owner=elle", "cockpit.calendars[1].url=http://agenda/ok"})
@Testcontainers
class CalendarRecoveryTest {

    @Container @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Container @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:3.9.1");

    @Autowired KafkaTemplate<String, String> template;
    @Autowired JdbcClient jdbc;
    @Autowired JsonMapper json;
    @Autowired CalendarImporter importer;

    @MockitoSpyBean CalendarStore store;       // le vrai, que l'on peut faire échouer
    @MockitoBean FeedFetcher fetcher;          // pas de réseau dans les tests

    @Test
    void reprendApresUnePannePassagereDeLaBase() {
        CalendarEvent event = event("toi", "Dentiste");
        doThrow(new IllegalStateException("base indisponible"))
                .doThrow(new IllegalStateException("base indisponible"))
                .doCallRealMethod()
                .when(store).upsert(any());

        template.send(CalendarEvent.TOPIC, "toi", json.writeValueAsString(event)).join();

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(rows(event.uid())).isEqualTo(1));
        verify(store, times(3)).upsert(any());          // deux échecs, puis le succès
    }

    @Test
    void metDeCoteUnMessageIllisibleSansBloquerLesSuivants() {
        String marker = "illisible-" + UUID.randomUUID();
        CalendarEvent next = event("elle", "Cinéma");

        template.send(CalendarEvent.TOPIC, "elle", marker).join();
        template.send(CalendarEvent.TOPIC, "elle", json.writeValueAsString(next)).join();

        assertThat(deadLetters(marker, Duration.ofSeconds(20))).isTrue();
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(rows(next.uid())).isEqualTo(1));
    }

    @Test
    void unAgendaInjoignableNEmpechePasLImportDeLAutre() throws Exception {
        String uid = "evt-" + UUID.randomUUID();
        when(fetcher.fetch(contains("en-panne"))).thenThrow(new IllegalStateException("délai dépassé"));
        when(fetcher.fetch(contains("ok"))).thenReturn(ics(uid));

        importer.importAll();

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(rows(uid)).isEqualTo(1));
    }

    // ---------- outils ----------

    private static CalendarEvent event(String owner, String summary) {
        Instant start = Instant.now().plus(Duration.ofDays(2));
        return CalendarEvent.of(owner, new IcsParser.Entry("evt-" + UUID.randomUUID(), summary, start, start.plusSeconds(3600), false));
    }

    private static String ics(String uid) {
        String day = java.time.LocalDate.now().plusDays(3).toString().replace("-", "");
        return String.join("\n", "BEGIN:VCALENDAR", "BEGIN:VEVENT", "UID:" + uid,
                "DTSTART:" + day + "T170000Z", "DTEND:" + day + "T180000Z", "SUMMARY:Sport", "END:VEVENT", "END:VCALENDAR");
    }

    private int rows(String uid) {
        return jdbc.sql("select count(*) from calendar_entries where uid = :uid").param("uid", uid).query(Integer.class).single();
    }

    /** Vrai si un message contenant ce marqueur arrive sur le topic de rebut avant la fin du délai. */
    private boolean deadLetters(String marker, Duration wait) {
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