package dev.cockpit.api.calendar.application;

import dev.cockpit.api.calendar.application.port.CalendarChangeListener;
import dev.cockpit.api.calendar.application.port.CalendarStore;
import dev.cockpit.api.calendar.domain.CalendarEntry;
import dev.cockpit.api.calendar.domain.CalendarEntryChanged;
import dev.cockpit.api.calendar.domain.CalendarFeedSynced;
import dev.cockpit.api.calendar.domain.IcsParser;
import dev.cockpit.api.shared.InvalidEventException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CalendarProjectionTest {

    static class InMemoryCalendarStore implements CalendarStore {
        final Map<String, CalendarEntry> entries = new LinkedHashMap<>();

        private static String key(String owner, String uid) { return owner + "|" + uid; }

        @Override public Optional<CalendarEntry> find(String owner, String uid) {
            return Optional.ofNullable(entries.get(key(owner, uid)));
        }

        @Override public boolean upsertIfChanged(CalendarEntry entry) {
            return !entry.equals(entries.put(key(entry.owner(), entry.uid()), entry));
        }

        @Override public List<CalendarEntry> deleteEntriesMissingFromFeed(String owner, Instant from, Instant to, List<String> keep) {
            List<CalendarEntry> deleted = entries.values().stream()
                    .filter(e -> e.owner().equals(owner) && !keep.contains(e.uid()))
                    .filter(e -> !e.end().isBefore(from) && !e.start().isAfter(to))
                    .toList();
            deleted.forEach(e -> entries.remove(key(e.owner(), e.uid())));
            return deleted;
        }

        @Override public List<CalendarEntry> between(Instant from, Instant to) {
            return entries.values().stream().filter(e -> e.start().isBefore(to) && e.end().isAfter(from)).toList();
        }
    }

    record Range(Instant start, Instant end) {}

    final InMemoryCalendarStore store = new InMemoryCalendarStore();
    final List<Range> touched = new ArrayList<>();
    final List<String> notified = new ArrayList<>();
    final CalendarChangeListener recordingListener = (start, end) -> touched.add(new Range(start, end));
    final CalendarProjection projection = new CalendarProjection(store, List.of(recordingListener), notified::add);

    private static final Instant MONDAY_TEN = Instant.parse("2026-12-07T09:00:00Z");

    private static CalendarEntryChanged entry(String uid, Instant start) {
        return CalendarEntryChanged.of("toi", new IcsParser.Entry(uid, "Dentiste", start, start.plusSeconds(3600), false));
    }

    @Test
    void sameEntryTwiceChangesNothingTheSecondTime() {
        assertThat(projection.apply(entry("a", MONDAY_TEN))).isTrue();
        assertThat(projection.apply(entry("a", MONDAY_TEN))).isFalse();

        assertThat(notified).containsExactly("calendar");
    }

    @Test
    void movedEntryTouchesBothItsFormerAndItsNewSlot() {
        projection.apply(entry("a", MONDAY_TEN));
        touched.clear();
        Instant nextDay = MONDAY_TEN.plus(Duration.ofDays(1));

        projection.apply(entry("a", nextDay));

        assertThat(touched).containsExactly(
                new Range(MONDAY_TEN, MONDAY_TEN.plusSeconds(3600)), new Range(nextDay, nextDay.plusSeconds(3600)));
    }

    @Test
    void syncDeletesWhatIsNoLongerInTheFeed() {
        projection.apply(entry("kept", MONDAY_TEN));
        projection.apply(entry("gone", MONDAY_TEN));

        boolean changed = projection.apply(CalendarFeedSynced.of("toi", MONDAY_TEN.minus(Duration.ofDays(1)),
                MONDAY_TEN.plus(Duration.ofDays(1)), List.of("kept")));

        assertThat(changed).isTrue();
        assertThat(store.entries.values()).extracting(CalendarEntry::uid).containsExactly("kept");
    }

    @Test
    void incompleteEntryIsRejectedWithoutRetry() {
        var incomplete = new CalendarEntryChanged(UUID.randomUUID(), "toi", null, "?", MONDAY_TEN, MONDAY_TEN, false);

        assertThatThrownBy(() -> projection.apply(incomplete)).isInstanceOf(InvalidEventException.class);
    }
}
