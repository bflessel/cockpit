package dev.cockpit.api.planning;

import dev.cockpit.api.IntegrationTest;
import dev.cockpit.api.planning.application.PlanningCommands;
import dev.cockpit.api.planning.domain.PlanningEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class PlanningFlowTest extends IntegrationTest {

    @Autowired PlanningCommands commands;
    @Autowired KafkaTemplate<String, String> template;
    @Autowired JdbcClient jdbc;

    @Test
    void laPresenceEtLesIndisponibilitesArriventEnBaseEtProduisentLeConflitDuBureau() {
        LocalDate day = LocalDate.now().plusDays(5);
        commands.setPresence("toi", day, "MAISON");
        commands.setPresence("elle", day, "MAISON");
        commands.addUnavailability("toi", day, LocalTime.of(10, 0), LocalTime.of(11, 0));
        commands.addUnavailability("elle", day, LocalTime.of(10, 30), LocalTime.of(12, 0));

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            assertThat(count("select count(*) from presence where day = :day and place = 'MAISON'", day)).isEqualTo(2);
            assertThat(count("select count(*) from conflicts where day = :day and rule = 'BUREAU'", day)).isEqualTo(1);
        });
    }

    @Test
    void changerDAvisSurSaPresenceRemplaceLAncienneValeur() {
        LocalDate day = LocalDate.now().plusDays(6);
        commands.setPresence("toi", day, "MAISON");
        commands.setPresence("toi", day, "BUREAU");

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(jdbc.sql("select place from presence where day = :day and person = 'toi'")
                        .param("day", day).query(String.class).optional()).contains("BUREAU"));
    }

    @Test
    void unEvenementInvalideNeBloquePasLesSuivants() {
        LocalDate day = LocalDate.now().plusDays(7);
        template.send(PlanningEvent.TOPIC, "toi", "{\"eventId\":\"6a1c3f1e-0000-0000-0000-000000000001\",\"type\":\"PRESENCE_SET\",\"person\":\"toi\",\"day\":\"" + day + "\",\"place\":\"PLAGE\"}").join();
        commands.setPresence("toi", day, "ABSENT");

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(count("select count(*) from presence where day = :day and place = 'ABSENT'", day)).isEqualTo(1));
        assertThat(count("select count(*) from presence where day = :day and place = 'PLAGE'", day)).isZero();
    }

    private int count(String sql, LocalDate day) {
        return jdbc.sql(sql).param("day", day).query(Integer.class).single();
    }
}
