package dev.cockpit.api.tasks.application;

import dev.cockpit.api.shared.ChangeNotifier;
import dev.cockpit.api.tasks.application.port.TaskStore;
import dev.cockpit.api.tasks.domain.Task;
import dev.cockpit.api.tasks.domain.TaskCompleted;
import dev.cockpit.api.tasks.domain.TaskCreated;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TaskProjection {

    static final String LIVE_TOPIC = "tasks";

    private final TaskStore store;
    private final ChangeNotifier notifier;

    public TaskProjection(TaskStore store, ChangeNotifier notifier) {
        this.store = store;
        this.notifier = notifier;
    }

    @Transactional
    public boolean applyOnce(TaskEvent event) {
        if (!store.markProcessedIfNew(event.eventId())) {
            return false;
        }
        switch (event) {
            case TaskCreated created -> store.create(created);
            case TaskCompleted(_, var taskId, _, var completedAt) -> store.complete(taskId, completedAt);
        }
        notifier.changed(LIVE_TOPIC);
        return true;
    }

    @Transactional(readOnly = true)
    public List<Task> findAll() {
        return store.findAll();
    }
}
