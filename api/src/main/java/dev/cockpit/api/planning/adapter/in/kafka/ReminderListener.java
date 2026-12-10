package dev.cockpit.api.planning.adapter.in.kafka;

import dev.cockpit.api.EventPayloadReader;
import dev.cockpit.api.planning.application.ReminderService;
import dev.cockpit.api.planning.domain.Reminder;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
class ReminderListener {

    private final ReminderService reminders;
    private final EventPayloadReader reader;

    ReminderListener(ReminderService reminders, EventPayloadReader reader) {
        this.reminders = reminders;
        this.reader = reader;
    }

    @KafkaListener(id = "reminders", topics = Reminder.TOPIC)
    void on(String payload) {
        reminders.recordOnce(reader.readOrRejectWithoutRetry(payload, Reminder.class));
    }
}
