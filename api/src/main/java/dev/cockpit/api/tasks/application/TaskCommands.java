package dev.cockpit.api.tasks.application;

import dev.cockpit.api.tasks.application.port.TaskEventPublisher;
import dev.cockpit.api.tasks.domain.TaskCreated;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.UUID;

@Service
public class TaskCommands {

    private final TaskEventPublisher publisher;

    public TaskCommands(TaskEventPublisher publisher) {
        this.publisher = publisher;
    }

    public UUID create(String title, String assignee, LocalDate dueDate, String actor) {
        TaskCreated event = TaskEvent.created(title, assignee, dueDate, actor);
        publisher.publishAndWaitForAcknowledgement(event);
        return event.taskId();
    }

    public void complete(UUID taskId, String actor) {
        publisher.publishAndWaitForAcknowledgement(TaskEvent.completed(taskId, actor));
    }
}
