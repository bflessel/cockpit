package dev.cockpit.api.calendar.adapter.out.kafka;

import dev.cockpit.api.calendar.application.port.CalendarEventPublisher;
import dev.cockpit.api.calendar.domain.CalendarEvent;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Component
class KafkaCalendarEventPublisher implements CalendarEventPublisher {

    private static final int ACKNOWLEDGEMENT_TIMEOUT_SECONDS = 10;

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    KafkaCalendarEventPublisher(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    @Override
    public void publish(CalendarEvent event) {
        send(event);
    }

    @Override
    public void publishAndWaitForAcknowledgement(CalendarEvent event) {
        try {
            send(event).get(ACKNOWLEDGEMENT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("Kafka did not acknowledge event " + event.eventId(), e);
        }
    }

    private CompletableFuture<SendResult<String, String>> send(CalendarEvent event) {
        String sameOwnerSamePartitionSoSyncArrivesAfterEntries = event.owner();
        return kafka.send(CalendarEvent.TOPIC, sameOwnerSamePartitionSoSyncArrivesAfterEntries, json.writeValueAsString(event));
    }
}
