package dev.cockpit.api.activity.application;

import dev.cockpit.api.activity.application.port.ActivityStore;
import dev.cockpit.api.activity.domain.ActivityLine;
import dev.cockpit.api.tasks.domain.TaskCreated;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class ActivityFeedTest {

    static class InMemoryActivityStore implements ActivityStore {
        final Set<UUID> events = new HashSet<>();
        final Map<UUID, String> createdTitles = new HashMap<>();
        final List<ActivityLine> lines = new ArrayList<>();

        @Override public Optional<String> titleOfCreatedTask(UUID taskId) { return Optional.ofNullable(createdTitles.get(taskId)); }

        @Override public boolean appendIfNew(UUID eventId, UUID taskId, ActivityLine line) {
            if (!events.add(eventId)) return false;
            if (line.kind().equals("CREATED")) createdTitles.put(taskId, line.title());
            lines.add(line);
            return true;
        }

        @Override public List<ActivityLine> latest() { return lines; }
    }

    final InMemoryActivityStore store = new InMemoryActivityStore();
    final List<String> notified = new ArrayList<>();
    final ActivityFeed feed = new ActivityFeed(store, notified::add);

    @Test
    void completedTaskTakesItsTitleFromTheCreationLine() {
        TaskCreated created = TaskEvent.created("Arroser les plantes", "elle", null, "toi");

        feed.recordOnce(created);
        feed.recordOnce(TaskEvent.completed(created.taskId(), "elle"));

        assertThat(store.lines).extracting(ActivityLine::kind, ActivityLine::actor, ActivityLine::title)
                .containsExactly(
                        tuple("CREATED", "toi", "Arroser les plantes"),
                        tuple("COMPLETED", "elle", "Arroser les plantes"));
    }

    @Test
    void replayedEventAddsNoLineAndNotifiesNobody() {
        TaskCreated created = TaskEvent.created("Pain", "toi", null, "toi");

        assertThat(feed.recordOnce(created)).isTrue();
        assertThat(feed.recordOnce(created)).isFalse();

        assertThat(store.lines).hasSize(1);
        assertThat(notified).containsExactly("activity");
    }
}
