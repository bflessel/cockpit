package dev.cockpit.api.tasks.application;

import dev.cockpit.api.tasks.application.port.TaskStore;
import dev.cockpit.api.tasks.domain.InvalidEventException;
import dev.cockpit.api.tasks.domain.Task;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** La règle, sans Kafka ni PostgreSQL : un faux port en mémoire suffit. */
class TaskProjectionTest {

    /** Un TaskStore de test : il retient ce qu'on lui demande. */
    static class InMemoryTaskStore implements TaskStore {
        final Set<UUID> processed = new HashSet<>();
        final List<UUID> created = new ArrayList<>();
        final List<UUID> completed = new ArrayList<>();

        @Override public boolean markProcessed(UUID eventId) { return processed.add(eventId); }
        @Override public void create(TaskEvent e) { created.add(e.taskId()); }
        @Override public void complete(UUID taskId, Instant at) { completed.add(taskId); }
        @Override public List<Task> findAll() { return List.of(); }
    }

    final InMemoryTaskStore store = new InMemoryTaskStore();
    final TaskProjection projection = new TaskProjection(store);

    @Test
    void un_evenement_recu_deux_fois_n_est_applique_qu_une_fois() {
        TaskEvent event = TaskEvent.created("Acheter du pain", "toi", null, "toi");

        assertThat(projection.apply(event)).isTrue();
        assertThat(projection.apply(event)).isFalse();

        assertThat(store.created).containsExactly(event.taskId());
    }

    @Test
    void terminer_une_tache_passe_par_le_port() {
        UUID taskId = UUID.randomUUID();

        projection.apply(TaskEvent.completed(taskId, "elle"));

        assertThat(store.completed).containsExactly(taskId);
    }

    @Test
    void un_type_inconnu_est_refuse() {
        TaskEvent unknown = new TaskEvent(UUID.randomUUID(), "RENAMED", UUID.randomUUID(),
            null, null, null, "toi", Instant.now());

        assertThatThrownBy(() -> projection.apply(unknown)).isInstanceOf(InvalidEventException.class);
    }
}
