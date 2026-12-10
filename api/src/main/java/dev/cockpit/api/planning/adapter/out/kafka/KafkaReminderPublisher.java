package dev.cockpit.api.planning.adapter.out.kafka;

import dev.cockpit.api.planning.application.port.ReminderPublisher;
import dev.cockpit.api.planning.domain.Reminder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
class KafkaReminderPublisher implements ReminderPublisher {

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    KafkaReminderPublisher(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    @Override
    public void publish(String person, Reminder reminder) {
        kafka.send(Reminder.TOPIC, person, json.writeValueAsString(reminder));
    }
}
