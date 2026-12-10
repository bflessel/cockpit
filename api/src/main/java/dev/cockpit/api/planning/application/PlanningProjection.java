package dev.cockpit.api.planning.application;

import dev.cockpit.api.planning.application.port.PlanningStore;
import dev.cockpit.api.planning.domain.PlanningEvent;
import dev.cockpit.api.planning.domain.PresenceSet;
import dev.cockpit.api.planning.domain.UnavailabilityAdded;
import dev.cockpit.api.shared.ChangeNotifier;
import dev.cockpit.api.shared.InvalidEventException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlanningProjection {

    static final String LIVE_TOPIC = "planning";

    private final PlanningStore store;
    private final ConflictService conflicts;
    private final ChangeNotifier notifier;

    public PlanningProjection(PlanningStore store, ConflictService conflicts, ChangeNotifier notifier) {
        this.store = store;
        this.conflicts = conflicts;
        this.notifier = notifier;
    }

    @Transactional
    public boolean applyOnce(PlanningEvent event) {
        rejectWhatNoRetryWillFix(event);
        if (!store.markProcessedIfNew(event.eventId())) return false;
        switch (event) {
            case PresenceSet presence -> {
                store.setPresence(presence);
                conflicts.refresh(presence.day());
            }
            case UnavailabilityAdded unavailability -> {
                store.addUnavailability(unavailability);
                conflicts.refreshEveryDayTouchedBy(unavailability.start(), unavailability.end());
            }
        }
        notifier.changed(LIVE_TOPIC);
        return true;
    }

    private static void rejectWhatNoRetryWillFix(PlanningEvent event) {
        boolean valid = switch (event) {
            case PresenceSet presence -> presence.hasValidFields();
            case UnavailabilityAdded unavailability -> unavailability.hasValidFields();
        };
        if (!valid) throw new InvalidEventException("Invalid planning event " + event.eventId());
    }
}
