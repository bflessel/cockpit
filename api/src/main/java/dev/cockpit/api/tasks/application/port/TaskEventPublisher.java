package dev.cockpit.api.tasks.application.port;

import dev.cockpit.api.tasks.domain.TaskEvent;

public interface TaskEventPublisher {

    void publishAndWaitForAcknowledgement(TaskEvent event);
}
