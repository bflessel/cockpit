package dev.cockpit.api.calendar.application;

import dev.cockpit.api.calendar.application.port.CalendarChangeListener;
import dev.cockpit.api.calendar.application.port.CalendarStore;
import dev.cockpit.api.calendar.domain.CalendarEntry;
import dev.cockpit.api.calendar.domain.CalendarEntryChanged;
import dev.cockpit.api.calendar.domain.CalendarEvent;
import dev.cockpit.api.calendar.domain.CalendarFeedSynced;
import dev.cockpit.api.shared.ChangeNotifier;
import dev.cockpit.api.shared.InvalidEventException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class CalendarProjection {

    static final String LIVE_TOPIC = "calendar";

    private final CalendarStore store;
    private final List<CalendarChangeListener> listeners;
    private final ChangeNotifier notifier;

    public CalendarProjection(CalendarStore store, List<CalendarChangeListener> listeners, ChangeNotifier notifier) {
        this.store = store;
        this.listeners = listeners;
        this.notifier = notifier;
    }

    @Transactional
    public boolean apply(CalendarEvent event) {
        boolean changed = switch (event) {
            case CalendarEntryChanged entry -> upsertWithoutDuplicates(entry);
            case CalendarFeedSynced sync -> deleteEntriesRemovedFromFeed(sync);
        };
        if (changed) notifier.changed(LIVE_TOPIC);
        return changed;
    }

    private boolean upsertWithoutDuplicates(CalendarEntryChanged event) {
        if (!event.hasAllRequiredFields()) {
            throw new InvalidEventException("Incomplete calendar entry");
        }
        Optional<CalendarEntry> previousVersion = store.find(event.owner(), event.uid());
        if (!store.upsertIfChanged(event.toEntry())) return false;
        previousVersion.ifPresent(this::releaseFormerSlot);
        notifyListeners(event.start(), event.end());
        return true;
    }

    private void releaseFormerSlot(CalendarEntry previous) {
        notifyListeners(previous.start(), previous.end());
    }

    private boolean deleteEntriesRemovedFromFeed(CalendarFeedSynced sync) {
        if (!sync.hasAllRequiredFields()) {
            throw new InvalidEventException("Incomplete calendar sync");
        }
        List<CalendarEntry> deleted = store.deleteEntriesMissingFromFeed(sync.owner(), sync.from(), sync.to(), sync.uids());
        deleted.forEach(this::releaseFormerSlot);
        return !deleted.isEmpty();
    }

    private void notifyListeners(Instant start, Instant end) {
        listeners.forEach(listener -> listener.entriesChangedBetween(start, end));
    }
}
