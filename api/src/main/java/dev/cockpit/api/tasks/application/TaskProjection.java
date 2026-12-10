package dev.cockpit.api.tasks.application;

import dev.cockpit.api.tasks.application.port.TaskStore;
import dev.cockpit.api.tasks.domain.InvalidEventException;
import dev.cockpit.api.tasks.domain.Task;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Cas d'usage : tenir l'état des tâches à jour à partir des événements, et le lire. */
@Service
public class TaskProjection {

    private final TaskStore store;

    public TaskProjection(TaskStore store) {
        this.store = store;
    }

    /** Applique un événement une seule fois. Renvoie false s'il avait déjà été traité. */
    @Transactional
    public boolean apply(TaskEvent event) {
        if (!store.markProcessed(event.eventId())) {
            return false;
        }
        switch (event.type()) {
            case "CREATED" -> store.create(event);
            case "COMPLETED" -> store.complete(event.taskId(), event.occurredAt());
            default -> throw new InvalidEventException("Type d'événement inconnu : " + event.type());
        }
        return true;
    }

    @Transactional(readOnly = true)
    public List<Task> findAll() {
        return store.findAll();
    }
}
