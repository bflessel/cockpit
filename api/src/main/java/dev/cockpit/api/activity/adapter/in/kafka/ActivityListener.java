package dev.cockpit.api.activity.adapter.in.kafka;

import dev.cockpit.api.EventPayloadReader;
import dev.cockpit.api.activity.application.ActivityFeed;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
class ActivityListener {

    private final ActivityFeed feed;
    private final EventPayloadReader reader;

    ActivityListener(ActivityFeed feed, EventPayloadReader reader) {
        this.feed = feed;
        this.reader = reader;
    }

    @KafkaListener(id = "activity", topics = TaskEvent.TOPIC)
    void separateConsumerGroupWithItsOwnOffsets(String payload) {
        feed.recordOnce(reader.readOrRejectWithoutRetry(payload, TaskEvent.class));
    }
}
