package dev.cockpit.api.activity.application;

import dev.cockpit.api.activity.application.port.ActivityStore;
import dev.cockpit.api.activity.domain.ActivityLine;
import dev.cockpit.api.shared.ChangeNotifier;
import dev.cockpit.api.tasks.domain.TaskCompleted;
import dev.cockpit.api.tasks.domain.TaskCreated;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ActivityFeed {

    static final String LIVE_TOPIC = "activity";
    static final String CREATED = "CREATED";
    static final String COMPLETED = "COMPLETED";

    private final ActivityStore store;
    private final ChangeNotifier notifier;

    public ActivityFeed(ActivityStore store, ChangeNotifier notifier) {
        this.store = store;
        this.notifier = notifier;
    }

    @Transactional
    public boolean recordOnce(TaskEvent event) {
        ActivityLine line = switch (event) {
            case TaskCreated(_, _, var title, _, _, var actor, var at) -> new ActivityLine(CREATED, actor, title, at);
            case TaskCompleted(_, var taskId, var actor, var at) ->
                    new ActivityLine(COMPLETED, actor, titleKeptFromCreation(taskId), at);
        };
        if (!store.appendIfNew(event.eventId(), event.taskId(), line)) return false;
        notifier.changed(LIVE_TOPIC);
        return true;
    }

    private String titleKeptFromCreation(UUID taskId) {
        return store.titleOfCreatedTask(taskId).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<ActivityLine> latest() {
        return store.latest();
    }
}
