package dev.cockpit.api.tasks.application.port;

import dev.cockpit.api.tasks.domain.TaskEvent;

/** Port de sortie : faire connaître un événement. L'application ne sait pas que c'est Kafka. */
public interface TaskEventPublisher {

    /** Ne rend la main qu'une fois l'événement confirmé. Lève une exception sinon. */
    void publish(TaskEvent event);
}
