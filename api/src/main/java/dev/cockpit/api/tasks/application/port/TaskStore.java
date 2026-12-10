package dev.cockpit.api.tasks.application.port;

import dev.cockpit.api.tasks.domain.Task;
import dev.cockpit.api.tasks.domain.TaskCreated;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface TaskStore {

    boolean markProcessedIfNew(UUID eventId);

    void create(TaskCreated created);

    void complete(UUID taskId, Instant at);

    List<Task> findAll();
}
