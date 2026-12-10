package dev.cockpit.api;

import dev.cockpit.api.calendar.domain.CalendarEvent;
import dev.cockpit.api.planning.domain.PlanningEvent;
import dev.cockpit.api.planning.domain.Reminder;
import dev.cockpit.api.shared.InvalidEventException;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

@Configuration
class KafkaConfig {

    private static final String DEAD_LETTER_SUFFIX = ".dlt";
    private static final String KEEP_FOREVER = "-1";
    private static final int PARTITIONS = 3;
    private static final int REPLICAS = 1;

    private static NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(PARTITIONS).replicas(REPLICAS).build();
    }

    private static NewTopic sourceOfTruthEventLogNeverDeletedNorCompacted(String name) {
        return TopicBuilder.name(name).partitions(PARTITIONS).replicas(REPLICAS)
                .config(TopicConfig.RETENTION_MS_CONFIG, KEEP_FOREVER)
                .config(TopicConfig.RETENTION_BYTES_CONFIG, KEEP_FOREVER)
                .build();
    }

    @Bean
    KafkaAdmin.NewTopics topics() {
        return new KafkaAdmin.NewTopics(
                sourceOfTruthEventLogNeverDeletedNorCompacted(TaskEvent.TOPIC),
                sourceOfTruthEventLogNeverDeletedNorCompacted(TaskEvent.TOPIC + DEAD_LETTER_SUFFIX),
                topic(CalendarEvent.TOPIC), topic(CalendarEvent.TOPIC + DEAD_LETTER_SUFFIX),
                sourceOfTruthEventLogNeverDeletedNorCompacted(PlanningEvent.TOPIC),
                sourceOfTruthEventLogNeverDeletedNorCompacted(PlanningEvent.TOPIC + DEAD_LETTER_SUFFIX),
                topic(Reminder.TOPIC), topic(Reminder.TOPIC + DEAD_LETTER_SUFFIX));
    }

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaOperations<Object, Object> kafka) {
        var recoverer = new DeadLetterPublishingRecoverer(kafka,
                (record, exception) -> new TopicPartition(record.topic() + DEAD_LETTER_SUFFIX, record.partition()));

        var backOff = new ExponentialBackOffWithMaxRetries(3);
        backOff.setInitialInterval(200);
        backOff.setMultiplier(2.0);

        var handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(InvalidEventException.class);
        return handler;
    }
}
