package dev.cockpit.api.planning.adapter.in.kafka;

import dev.cockpit.api.EventPayloadReader;
import dev.cockpit.api.planning.application.PlanningProjection;
import dev.cockpit.api.planning.domain.PlanningEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
class PlanningListener {

    private final PlanningProjection projection;
    private final EventPayloadReader reader;

    PlanningListener(PlanningProjection projection, EventPayloadReader reader) {
        this.projection = projection;
        this.reader = reader;
    }

    @KafkaListener(id = "planning-projection", topics = PlanningEvent.TOPIC)
    void on(String payload) {
        projection.applyOnce(reader.readOrRejectWithoutRetry(payload, PlanningEvent.class));
    }
}
