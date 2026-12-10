package dev.cockpit.api.tasks.adapter.in.kafka;

import dev.cockpit.api.EventPayloadReader;
import dev.cockpit.api.tasks.application.TaskProjection;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
class TaskListener {

    private final TaskProjection projection;
    private final EventPayloadReader reader;

    TaskListener(TaskProjection projection, EventPayloadReader reader) {
        this.projection = projection;
        this.reader = reader;
    }

    @KafkaListener(id = "tasks-projection", topics = TaskEvent.TOPIC)
    void offsetIsCommittedOnlyAfterNormalReturn(String payload) {
        projection.applyOnce(reader.readOrRejectWithoutRetry(payload, TaskEvent.class));
    }
}
