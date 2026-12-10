package dev.cockpit.api.tasks.application;

import dev.cockpit.api.tasks.application.port.TaskEventPublisher;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.UUID;

/** Cas d'usage : demander un changement. Rien n'est écrit en base ici, on publie un fait. */
@Service
public class TaskCommands {

    private final TaskEventPublisher publisher;

    public TaskCommands(TaskEventPublisher publisher) {
        this.publisher = publisher;
    }

    public UUID create(String title, String assignee, LocalDate dueDate, String actor) {
        TaskEvent event = TaskEvent.created(title, assignee, dueDate, actor);
        publisher.publish(event);
        return event.taskId();
    }

    public void complete(UUID taskId, String actor) {
        publisher.publish(TaskEvent.completed(taskId, actor));
    }
}
