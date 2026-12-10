package dev.cockpit.api.tasks.adapter.out.kafka;

import dev.cockpit.api.tasks.application.port.TaskEventPublisher;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.TimeUnit;

/** Adaptateur de sortie : publie les événements des tâches dans Kafka. */
@Component
class KafkaTaskEventPublisher implements TaskEventPublisher {

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    KafkaTaskEventPublisher(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    @Override
    public void publish(TaskEvent event) {
        try {
            // Clé = identifiant de la tâche : tous ses événements vont dans la même partition, dans l'ordre.
            kafka.send(TaskEvent.TOPIC, event.taskId().toString(), json.writeValueAsString(event))
                 .get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("Kafka n'a pas confirmé l'événement " + event.eventId(), e);
        }
    }
}
