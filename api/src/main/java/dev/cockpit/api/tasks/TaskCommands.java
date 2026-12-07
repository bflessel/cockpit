package dev.cockpit.api.tasks;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class TaskCommands {

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    public TaskCommands(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    public UUID create(String title, String assignee, LocalDate dueDate, String actor) {
        TaskEvent event = TaskEvent.created(title, assignee, dueDate, actor);
        publish(event);
        return event.taskId();
    }

    public void complete(UUID taskId, String actor) {
        publish(TaskEvent.completed(taskId, actor));
    }

    private void publish(TaskEvent event) {
        try {
            // Clé = identifiant de la tâche : tous ses événements vont dans la même partition, dans l'ordre.
            kafka.send(TaskEvent.TOPIC, event.taskId().toString(), json.writeValueAsString(event))
                    .get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("Kafka n'a pas confirmé l'événement " + event.eventId(), e);
        }
    }
}