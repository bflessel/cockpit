package dev.cockpit.api.calendar.adapter.in.kafka;

import dev.cockpit.api.EventPayloadReader;
import dev.cockpit.api.calendar.application.CalendarProjection;
import dev.cockpit.api.calendar.domain.CalendarEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
class CalendarListener {

    private final CalendarProjection projection;
    private final EventPayloadReader reader;

    CalendarListener(CalendarProjection projection, EventPayloadReader reader) {
        this.projection = projection;
        this.reader = reader;
    }

    @KafkaListener(id = "calendar-projection", topics = CalendarEvent.TOPIC)
    void on(String payload) {
        projection.apply(reader.readOrRejectWithoutRetry(payload, CalendarEvent.class));
    }
}
