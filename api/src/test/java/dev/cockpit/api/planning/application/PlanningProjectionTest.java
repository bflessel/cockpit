package dev.cockpit.api.planning.application;

import dev.cockpit.api.calendar.application.CalendarQueries;
import dev.cockpit.api.calendar.application.port.CalendarStore;
import dev.cockpit.api.calendar.domain.CalendarEntry;
import dev.cockpit.api.planning.application.port.ConflictStore;
import dev.cockpit.api.planning.application.port.PlanningStore;
import dev.cockpit.api.planning.domain.Conflicts;
import dev.cockpit.api.planning.domain.DayConflict;
import dev.cockpit.api.planning.domain.PlanningEvent;
import dev.cockpit.api.planning.domain.PresenceSet;
import dev.cockpit.api.planning.domain.Unavailability;
import dev.cockpit.api.planning.domain.UnavailabilityAdded;
import dev.cockpit.api.shared.InvalidEventException;
import dev.cockpit.api.shared.Zones;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PlanningProjectionTest {

    static class InMemoryPlanningStore implements PlanningStore {
        final Set<UUID> processed = new HashSet<>();
        final Map<String, String> placeByDayAndPerson = new HashMap<>();
        final List<Unavailability> unavailabilities = new ArrayList<>();

        @Override public boolean markProcessedIfNew(UUID eventId) { return processed.add(eventId); }
        @Override public void setPresence(PresenceSet p) { placeByDayAndPerson.put(p.day() + "|" + p.person(), p.place()); }
        @Override public void addUnavailability(UnavailabilityAdded u) { unavailabilities.add(new Unavailability(u.person(), u.start(), u.end())); }
        @Override public List<Unavailability> unavailabilitiesOverlapping(Instant from, Instant to) {
            return unavailabilities.stream().filter(u -> u.start().isBefore(to) && u.end().isAfter(from)).toList();
        }
        @Override public int peopleAtHome(LocalDate day) {
            return (int) placeByDayAndPerson.entrySet().stream()
                    .filter(e -> e.getKey().startsWith(day + "|") && e.getValue().equals(PresenceSet.AT_HOME)).count();
        }
    }

    static class InMemoryConflictStore implements ConflictStore {
        final Map<LocalDate, List<Conflicts.Conflict>> byDay = new HashMap<>();

        @Override public void replaceConflictsOfDay(LocalDate day, List<Conflicts.Conflict> conflicts) { byDay.put(day, conflicts); }
        @Override public List<DayConflict> between(LocalDate from, LocalDate toExclusive) { return List.of(); }
    }

    static class EmptyCalendar implements CalendarStore {
        @Override public Optional<CalendarEntry> find(String owner, String uid) { return Optional.empty(); }
        @Override public boolean upsertIfChanged(CalendarEntry entry) { return false; }
        @Override public List<CalendarEntry> deleteEntriesMissingFromFeed(String o, Instant f, Instant t, List<String> k) { return List.of(); }
        @Override public List<CalendarEntry> between(Instant from, Instant to) { return List.of(); }
    }

    private static final LocalDate DAY = LocalDate.of(2026, 12, 10);

    final InMemoryPlanningStore store = new InMemoryPlanningStore();
    final InMemoryConflictStore conflicts = new InMemoryConflictStore();
    final List<String> notified = new ArrayList<>();
    final PlanningProjection projection = new PlanningProjection(store,
            new ConflictService(store, conflicts, new CalendarQueries(new EmptyCalendar())), notified::add);

    private static Instant at(int hour) {
        return DAY.atTime(hour, 0).atZone(Zones.PARIS).toInstant();
    }

    @Test
    void bothAtHomeAndBusyAtOnceProducesTheHomeOfficeConflict() {
        projection.applyOnce(PlanningEvent.presence("toi", DAY, "MAISON"));
        projection.applyOnce(PlanningEvent.presence("elle", DAY, "MAISON"));
        projection.applyOnce(PlanningEvent.unavailable("toi", DAY, at(10), at(11)));
        projection.applyOnce(PlanningEvent.unavailable("elle", DAY, at(10), at(12)));

        assertThat(conflicts.byDay.get(DAY)).extracting(Conflicts.Conflict::rule).containsExactly("BUREAU");
        assertThat(notified).containsOnly("planning").hasSize(4);
    }

    @Test
    void eventReceivedTwiceIsAppliedOnce() {
        PresenceSet presence = PlanningEvent.presence("toi", DAY, "BUREAU");

        assertThat(projection.applyOnce(presence)).isTrue();
        assertThat(projection.applyOnce(presence)).isFalse();
    }

    @Test
    void unknownPlaceIsRejectedWithoutRetry() {
        var beach = new PresenceSet(UUID.randomUUID(), "toi", DAY, "PLAGE");

        assertThatThrownBy(() -> projection.applyOnce(beach)).isInstanceOf(InvalidEventException.class);
        assertThat(store.processed).isEmpty();
    }

    @Test
    void unavailabilityEndingBeforeItStartsIsRejected() {
        var reversed = new UnavailabilityAdded(UUID.randomUUID(), "toi", DAY, UUID.randomUUID(), at(11), at(10));

        assertThatThrownBy(() -> projection.applyOnce(reversed)).isInstanceOf(InvalidEventException.class);
    }
}
