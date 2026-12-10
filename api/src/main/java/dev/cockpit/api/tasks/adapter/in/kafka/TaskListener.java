package dev.cockpit.api.tasks.adapter.in.kafka;

import dev.cockpit.api.live.LiveHub;
import dev.cockpit.api.tasks.application.TaskProjection;
import dev.cockpit.api.tasks.domain.InvalidEventException;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
class TaskListener {

    private final TaskProjection projection;
    private final LiveHub live;
    private final JsonMapper json;

    TaskListener(TaskProjection projection, LiveHub live, JsonMapper json) {
        this.projection = projection;
        this.live = live;
        this.json = json;
    }

    // L'offset n'est validé qu'après le retour normal de cette méthode.
    @KafkaListener(id = "tasks-projection", topics = TaskEvent.TOPIC)
    void on(String payload) {
        TaskEvent event;
        try {
            event = json.readValue(payload, TaskEvent.class);
        } catch (Exception e) {
            throw new InvalidEventException("Événement illisible", e);
        }
        if (projection.apply(event)) {
            live.broadcast("tasks");             // après le commit : les écrans peuvent recharger
        }
    }
}