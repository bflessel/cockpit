package dev.cockpit.api.tasks.application;

import dev.cockpit.api.shared.ChangeNotifier;
import dev.cockpit.api.tasks.application.port.TaskStore;
import dev.cockpit.api.tasks.domain.Task;
import dev.cockpit.api.tasks.domain.TaskCreated;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TaskProjectionTest {

    static class InMemoryTaskStore implements TaskStore {
        final Set<UUID> processed = new HashSet<>();
        final List<UUID> created = new ArrayList<>();
        final List<UUID> completed = new ArrayList<>();

        @Override public boolean markProcessedIfNew(UUID eventId) { return processed.add(eventId); }
        @Override public void create(TaskCreated e) { created.add(e.taskId()); }
        @Override public void complete(UUID taskId, Instant at) { completed.add(taskId); }
        @Override public List<Task> findAll() { return List.of(); }
    }

    static class RecordingNotifier implements ChangeNotifier {
        final List<String> topics = new ArrayList<>();

        @Override public void changed(String topic) { topics.add(topic); }
    }

    final InMemoryTaskStore store = new InMemoryTaskStore();
    final RecordingNotifier notifier = new RecordingNotifier();
    final TaskProjection projection = new TaskProjection(store, notifier);

    @Test
    void eventReceivedTwiceIsAppliedOnce() {
        TaskEvent event = TaskEvent.created("Acheter du pain", "toi", null, "toi");

        assertThat(projection.applyOnce(event)).isTrue();
        assertThat(projection.applyOnce(event)).isFalse();

        assertThat(store.created).containsExactly(event.taskId());
        assertThat(notifier.topics).containsExactly("tasks");
    }

    @Test
    void completingATaskGoesThroughThePort() {
        UUID taskId = UUID.randomUUID();

        projection.applyOnce(TaskEvent.completed(taskId, "elle"));

        assertThat(store.completed).containsExactly(taskId);
    }
}
