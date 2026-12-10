package dev.cockpit.api.tasks;

import dev.cockpit.api.tasks.application.TaskCommands;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@Testcontainers
class TaskFlowTest {

    @Container @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Container @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:3.9.1");

    @Autowired KafkaTemplate<String, String> template;
    @Autowired JdbcClient jdbc;
    @Autowired JsonMapper json;
    @Autowired TaskCommands commands;

    @Test
    void uneTacheCreeeArriveDansLaProjection() {
        var id = commands.create("Acheter du pain", "toi", null, "toi");

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(count(id.toString())).isEqualTo(1));
    }

    @Test
    void leMemeEvenementRecuDeuxFoisNeCreeQuUneTache() {
        TaskEvent event = TaskEvent.created("Sortir les poubelles", "elle", null, "toi");
        String payload = json.writeValueAsString(event);

        template.send(TaskEvent.TOPIC, event.taskId().toString(), payload).join();
        template.send(TaskEvent.TOPIC, event.taskId().toString(), payload).join();     // doublon

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(count(event.taskId().toString())).isEqualTo(1));
        await().during(Duration.ofSeconds(3)).atMost(Duration.ofSeconds(10))
                .until(() -> count(event.taskId().toString()) == 1);
        assertThat(jdbc.sql("select count(*) from processed_events where event_id = :id")
                .param("id", event.eventId()).query(Integer.class).single()).isEqualTo(1);
    }

    private int count(String taskId) {
        return jdbc.sql("select count(*) from tasks where id = cast(:id as uuid)")
                .param("id", taskId).query(Integer.class).single();
    }
}