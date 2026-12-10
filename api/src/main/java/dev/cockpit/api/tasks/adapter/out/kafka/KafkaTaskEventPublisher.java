package dev.cockpit.api.tasks.adapter.out.kafka;

import dev.cockpit.api.tasks.application.port.TaskEventPublisher;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.TimeUnit;

@Component
class KafkaTaskEventPublisher implements TaskEventPublisher {

    private static final int ACKNOWLEDGEMENT_TIMEOUT_SECONDS = 5;

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    KafkaTaskEventPublisher(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    @Override
    public void publishAndWaitForAcknowledgement(TaskEvent event) {
        String keepsEventsOfOneTaskInOrder = event.taskId().toString();
        try {
            kafka.send(TaskEvent.TOPIC, keepsEventsOfOneTaskInOrder, json.writeValueAsString(event))
                 .get(ACKNOWLEDGEMENT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("Kafka did not acknowledge event " + event.eventId(), e);
        }
    }
}
