package dev.cockpit.api;

import dev.cockpit.api.calendar.domain.CalendarEvent;
import dev.cockpit.api.planning.application.Reminders;
import dev.cockpit.api.planning.domain.PlanningEvent;
import dev.cockpit.api.tasks.domain.InvalidEventException;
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

    private static NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }

    /**
     * Un journal d'événements qui fait foi : on ne l'efface jamais. Sans ça, Kafka supprime au bout de 7 jours
     * et il devient impossible de reconstruire une projection. Pas de compaction non plus : elle ne garderait
     * que le dernier événement de chaque tâche, et la création serait perdue.
     */
    private static NewTopic eventLog(String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1)
                .config(TopicConfig.RETENTION_MS_CONFIG, "-1")
                .config(TopicConfig.RETENTION_BYTES_CONFIG, "-1")
                .build();
    }

    @Bean
    KafkaAdmin.NewTopics topics() {
        return new KafkaAdmin.NewTopics(
                eventLog(TaskEvent.TOPIC), eventLog(TaskEvent.TOPIC + ".dlt"),
                topic(CalendarEvent.TOPIC), topic(CalendarEvent.TOPIC + ".dlt"),
                eventLog(PlanningEvent.TOPIC), eventLog(PlanningEvent.TOPIC + ".dlt"),
                topic(Reminders.TOPIC), topic(Reminders.TOPIC + ".dlt"));
    }

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaOperations<Object, Object> kafka) {
        var recoverer = new DeadLetterPublishingRecoverer(kafka,
                (record, exception) -> new TopicPartition(record.topic() + ".dlt", record.partition()));

        var backOff = new ExponentialBackOffWithMaxRetries(3);
        backOff.setInitialInterval(200);
        backOff.setMultiplier(2.0);

        var handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(InvalidEventException.class);
        return handler;
    }
}