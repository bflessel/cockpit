package dev.cockpit.api.calendar.adapter.in.kafka;

import dev.cockpit.api.calendar.adapter.out.jdbc.CalendarStore;
import dev.cockpit.api.calendar.domain.CalendarEvent;
import dev.cockpit.api.calendar.domain.CalendarFeedSynced;
import dev.cockpit.api.live.LiveHub;
import dev.cockpit.api.planning.application.ConflictService;
import dev.cockpit.api.tasks.domain.InvalidEventException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * Tient la table des rendez-vous à jour. Pas besoin de table des événements traités : écrire deux fois
 * le même rendez-vous ne change rien, et c'est la base qui dit si quelque chose a changé.
 */
@Component
public class CalendarProjection {

    private final CalendarStore store;
    private final TransactionTemplate transaction;
    private final LiveHub live;
    private final JsonMapper json;
    private final ConflictService conflicts;

    public CalendarProjection(CalendarStore store, TransactionTemplate transaction,
                              LiveHub live, JsonMapper json, ConflictService conflicts) {
        this.store = store;
        this.transaction = transaction;
        this.live = live;
        this.json = json;
        this.conflicts = conflicts;
    }

    @KafkaListener(id = "calendar-projection", topics = CalendarEvent.TOPIC)
    void on(String payload) {
        JsonNode node;
        try {
            node = json.readTree(payload);
        } catch (Exception e) {
            throw new InvalidEventException("Rendez-vous illisible", e);      // définitif : pas de nouvelle tentative
        }
        boolean changed = node.has("type") && CalendarFeedSynced.TYPE.equals(node.get("type").asString())
                ? synced(json.treeToValue(node, CalendarFeedSynced.class))
                : changed(json.treeToValue(node, CalendarEvent.class));
        if (changed) live.broadcast("week");
    }

    private boolean changed(CalendarEvent event) {
        if (event.owner() == null || event.uid() == null || event.start() == null || event.end() == null) {
            throw new InvalidEventException("Rendez-vous incomplet");
        }
        return Boolean.TRUE.equals(transaction.execute(status -> {
            var before = store.find(event.owner(), event.uid());
            if (!store.upsert(event)) return false;
            // Un rendez-vous déplacé libère son ancien jour : on le recalcule aussi.
            before.ifPresent(old -> conflicts.refresh(old.start(), old.end()));
            conflicts.refresh(event.start(), event.end());
            return true;
        }));
    }

    private boolean synced(CalendarFeedSynced sync) {
        if (sync.owner() == null || sync.from() == null || sync.to() == null || sync.uids() == null) {
            throw new InvalidEventException("Synchronisation incomplète");
        }
        return Boolean.TRUE.equals(transaction.execute(status -> {
            List<CalendarStore.Row> deleted = store.deleteMissing(sync.owner(), sync.from(), sync.to(), sync.uids());
            deleted.forEach(row -> conflicts.refresh(row.start(), row.end()));
            return !deleted.isEmpty();
        }));
    }
}
