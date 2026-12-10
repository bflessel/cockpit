package dev.cockpit.api.tasks.application.port;

import dev.cockpit.api.tasks.domain.Task;
import dev.cockpit.api.tasks.domain.TaskEvent;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Port de sortie : l'état des tâches. L'application ne sait pas que c'est PostgreSQL. */
public interface TaskStore {

    /** Note qu'un événement est traité. Renvoie false s'il l'était déjà. */
    boolean markProcessed(UUID eventId);

    void create(TaskEvent created);

    void complete(UUID taskId, Instant at);

    List<Task> findAll();
}
