package dev.cockpit.api.planning.adapter.out.kafka;

import dev.cockpit.api.planning.application.port.PlanningEventPublisher;
import dev.cockpit.api.planning.domain.PlanningEvent;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.TimeUnit;

@Component
class KafkaPlanningEventPublisher implements PlanningEventPublisher {

    private static final int ACKNOWLEDGEMENT_TIMEOUT_SECONDS = 5;

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    KafkaPlanningEventPublisher(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    @Override
    public void publishAndWaitForAcknowledgement(PlanningEvent event) {
        String keepsEventsOfOnePersonInOrder = event.person();
        try {
            kafka.send(PlanningEvent.TOPIC, keepsEventsOfOnePersonInOrder, json.writeValueAsString(event))
                 .get(ACKNOWLEDGEMENT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("Kafka did not acknowledge event " + event.eventId(), e);
        }
    }
}
