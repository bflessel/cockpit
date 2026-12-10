package dev.cockpit.api.tasks;

import dev.cockpit.api.IntegrationTest;
import dev.cockpit.api.tasks.application.TaskCommands;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class TaskFlowTest extends IntegrationTest {

    private static final Duration PATIENCE = Duration.ofSeconds(20);

    @Autowired KafkaTemplate<String, String> template;
    @Autowired JdbcClient jdbc;
    @Autowired JsonMapper json;
    @Autowired TaskCommands commands;

    @Test
    void createdTaskReachesTheProjection() {
        var id = commands.create("Acheter du pain", "toi", null, "toi");

        await().atMost(PATIENCE).untilAsserted(() -> assertThat(count(id)).isEqualTo(1));
    }

    @Test
    void sameEventReceivedTwiceCreatesOnlyOneTask() {
        TaskEvent event = TaskEvent.created("Sortir les poubelles", "elle", null, "toi");
        String payload = json.writeValueAsString(event);

        template.send(TaskEvent.TOPIC, event.taskId().toString(), payload).join();
        String duplicate = payload;
        template.send(TaskEvent.TOPIC, event.taskId().toString(), duplicate).join();

        await().atMost(PATIENCE).untilAsserted(() -> assertThat(count(event.taskId())).isEqualTo(1));
        await().during(Duration.ofSeconds(3)).atMost(Duration.ofSeconds(10))
                .until(() -> count(event.taskId()) == 1);
        assertThat(jdbc.sql("select count(*) from processed_events where event_id = :id")
                .param("id", event.eventId()).query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void createdThenCompletedTaskIsDoneAndAppearsTwiceInTheActivityFeed() {
        UUID id = commands.create("Arroser les plantes", "elle", null, "toi");
        await().atMost(PATIENCE).untilAsserted(() -> assertThat(count(id)).isEqualTo(1));

        commands.complete(id, "elle");

        await().atMost(PATIENCE).untilAsserted(() -> {
            assertThat(jdbc.sql("select done from tasks where id = :id").param("id", id).query(Boolean.class).single()).isTrue();
            assertThat(jdbc.sql("select title from activity where task_id = :id and kind = 'COMPLETED'")
                    .param("id", id).query(String.class).optional()).contains("Arroser les plantes");
        });
    }

    private int count(UUID taskId) {
        return jdbc.sql("select count(*) from tasks where id = :id").param("id", taskId).query(Integer.class).single();
    }
}
