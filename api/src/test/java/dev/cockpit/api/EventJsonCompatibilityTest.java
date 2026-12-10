package dev.cockpit.api;

import dev.cockpit.api.calendar.adapter.out.kafka.CalendarEventJson;
import dev.cockpit.api.calendar.domain.CalendarEntryChanged;
import dev.cockpit.api.calendar.domain.CalendarEvent;
import dev.cockpit.api.calendar.domain.CalendarFeedSynced;
import dev.cockpit.api.calendar.domain.IcsParser;
import dev.cockpit.api.planning.adapter.out.kafka.PlanningEventJson;
import dev.cockpit.api.planning.domain.PlanningEvent;
import dev.cockpit.api.planning.domain.PresenceSet;
import dev.cockpit.api.planning.domain.Reminder;
import dev.cockpit.api.planning.domain.UnavailabilityAdded;
import dev.cockpit.api.shared.InvalidEventException;
import dev.cockpit.api.tasks.adapter.out.kafka.TaskEventJson;
import dev.cockpit.api.tasks.domain.TaskCompleted;
import dev.cockpit.api.tasks.domain.TaskCreated;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventJsonCompatibilityTest {

    private static final JsonMapper PLAIN_JACKSON_DEFAULTS_WITH_OUR_MIXINS = mapper();
    private static final EventPayloadReader reader = new EventPayloadReader(PLAIN_JACKSON_DEFAULTS_WITH_OUR_MIXINS);

    private static JsonMapper mapper() {
        JsonMapper.Builder builder = JsonMapper.builder();
        new TaskEventJson().customize(builder);
        new CalendarEventJson().customize(builder);
        new PlanningEventJson().customize(builder);
        return builder.build();
    }

    private static <T> T read(String payload, Class<T> type) {
        return reader.readOrRejectWithoutRetry(payload, type);
    }

    private static JsonNode tree(Object event) {
        return PLAIN_JACKSON_DEFAULTS_WITH_OUR_MIXINS.readTree(PLAIN_JACKSON_DEFAULTS_WITH_OUR_MIXINS.writeValueAsString(event));
    }

    @Nested
    class PayloadsWrittenByThePreviousVersion {

        @Test
        void taskCreated() {
            String legacy = """
                    {"eventId":"11111111-1111-1111-1111-111111111111","type":"CREATED",
                     "taskId":"22222222-2222-2222-2222-222222222222","title":"Acheter du pain","assignee":"toi",
                     "dueDate":"2026-12-08","actor":"elle","occurredAt":"2026-12-01T09:00:00Z"}
                    """;

            assertThat(read(legacy, TaskEvent.class)).isEqualTo(new TaskCreated(
                    UUID.fromString("11111111-1111-1111-1111-111111111111"),
                    UUID.fromString("22222222-2222-2222-2222-222222222222"),
                    "Acheter du pain", "toi", LocalDate.of(2026, 12, 8), "elle", Instant.parse("2026-12-01T09:00:00Z")));
        }

        @Test
        void taskCompletedWithItsNullTitleAssigneeAndDueDate() {
            String legacy = """
                    {"eventId":"33333333-3333-3333-3333-333333333333","type":"COMPLETED",
                     "taskId":"22222222-2222-2222-2222-222222222222","title":null,"assignee":null,
                     "dueDate":null,"actor":"toi","occurredAt":"2026-12-02T18:30:00Z"}
                    """;

            assertThat(read(legacy, TaskEvent.class)).isEqualTo(new TaskCompleted(
                    UUID.fromString("33333333-3333-3333-3333-333333333333"),
                    UUID.fromString("22222222-2222-2222-2222-222222222222"),
                    "toi", Instant.parse("2026-12-02T18:30:00Z")));
        }

        @Test
        void presenceSetWithItsNullUnavailabilityFields() {
            String legacy = """
                    {"eventId":"44444444-4444-4444-4444-444444444444","type":"PRESENCE_SET","person":"toi",
                     "day":"2026-12-03","place":"MAISON","unavailabilityId":null,"start":null,"end":null}
                    """;

            assertThat(read(legacy, PlanningEvent.class)).isEqualTo(new PresenceSet(
                    UUID.fromString("44444444-4444-4444-4444-444444444444"), "toi", LocalDate.of(2026, 12, 3), "MAISON"));
        }

        @Test
        void unavailabilityAddedWithItsNullPlace() {
            String legacy = """
                    {"eventId":"55555555-5555-5555-5555-555555555555","type":"UNAVAILABLE_ADDED","person":"elle",
                     "day":"2026-12-03","place":null,"unavailabilityId":"66666666-6666-6666-6666-666666666666",
                     "start":"2026-12-03T09:00:00Z","end":"2026-12-03T10:00:00Z"}
                    """;

            assertThat(read(legacy, PlanningEvent.class)).isEqualTo(new UnavailabilityAdded(
                    UUID.fromString("55555555-5555-5555-5555-555555555555"), "elle", LocalDate.of(2026, 12, 3),
                    UUID.fromString("66666666-6666-6666-6666-666666666666"),
                    Instant.parse("2026-12-03T09:00:00Z"), Instant.parse("2026-12-03T10:00:00Z")));
        }

        @Test
        void calendarEntryWithoutAnyTypeFieldIsAnEntryChanged() {
            String legacy = """
                    {"eventId":"77777777-7777-7777-7777-777777777777","owner":"toi","uid":"a1@google.com",
                     "summary":"Dentiste","start":"2026-12-03T17:00:00Z","end":"2026-12-03T18:00:00Z","allDay":false}
                    """;

            assertThat(read(legacy, CalendarEvent.class)).isEqualTo(new CalendarEntryChanged(
                    UUID.fromString("77777777-7777-7777-7777-777777777777"), "toi", "a1@google.com", "Dentiste",
                    Instant.parse("2026-12-03T17:00:00Z"), Instant.parse("2026-12-03T18:00:00Z"), false));
        }

        @Test
        void calendarFeedSyncedWithTypeFirst() {
            String legacy = """
                    {"type":"FEED_SYNCED","eventId":"88888888-8888-8888-8888-888888888888","owner":"elle",
                     "from":"2026-11-30T09:00:00Z","to":"2026-12-28T09:00:00Z","uids":["a","b"]}
                    """;

            assertThat(read(legacy, CalendarEvent.class)).isEqualTo(new CalendarFeedSynced(
                    UUID.fromString("88888888-8888-8888-8888-888888888888"), "elle",
                    Instant.parse("2026-11-30T09:00:00Z"), Instant.parse("2026-12-28T09:00:00Z"), List.of("a", "b")));
        }

        @Test
        void reminder() {
            String legacy = """
                    {"eventId":"99999999-9999-9999-9999-999999999999","message":"toi : « Dentiste » à 18:00"}
                    """;

            assertThat(read(legacy, Reminder.class)).isEqualTo(new Reminder(
                    UUID.fromString("99999999-9999-9999-9999-999999999999"), "toi : « Dentiste » à 18:00"));
        }
    }

    @Nested
    class NewEventsRoundTrip {

        @Test
        void taskEventsKeepTheirLegacyTypeNames() {
            TaskCreated created = TaskEvent.created("Pain", "toi", LocalDate.of(2026, 12, 8), "elle");
            TaskCompleted completed = TaskEvent.completed(created.taskId(), "toi");

            assertThat(tree(created).get("type").asString()).isEqualTo("CREATED");
            assertThat(tree(completed).get("type").asString()).isEqualTo("COMPLETED");
            assertThat(roundTrip(created, TaskEvent.class)).isEqualTo(created);
            assertThat(roundTrip(completed, TaskEvent.class)).isEqualTo(completed);
        }

        @Test
        void planningEventsKeepTheirLegacyTypeNames() {
            PresenceSet presence = PlanningEvent.presence("toi", LocalDate.of(2026, 12, 3), "BUREAU");
            UnavailabilityAdded unavailable = PlanningEvent.unavailable("elle", LocalDate.of(2026, 12, 3),
                    Instant.parse("2026-12-03T09:00:00Z"), Instant.parse("2026-12-03T10:00:00Z"));

            assertThat(tree(presence).get("type").asString()).isEqualTo("PRESENCE_SET");
            assertThat(tree(unavailable).get("type").asString()).isEqualTo("UNAVAILABLE_ADDED");
            assertThat(roundTrip(presence, PlanningEvent.class)).isEqualTo(presence);
            assertThat(roundTrip(unavailable, PlanningEvent.class)).isEqualTo(unavailable);
        }

        @Test
        void calendarEventsNowCarryAType() {
            Instant start = Instant.parse("2026-12-03T17:00:00Z");
            CalendarEntryChanged entry = CalendarEntryChanged.of("toi",
                    new IcsParser.Entry("uid-1", "Dentiste", start, start.plusSeconds(3600), false));
            CalendarFeedSynced sync = CalendarFeedSynced.of("toi", start, start.plusSeconds(86_400), List.of("uid-1"));

            assertThat(tree(entry).get("type").asString()).isEqualTo("ENTRY_CHANGED");
            assertThat(tree(sync).get("type").asString()).isEqualTo("FEED_SYNCED");
            assertThat(tree(sync).has("uids")).isTrue();
            assertThat(roundTrip(entry, CalendarEvent.class)).isEqualTo(entry);
            assertThat(roundTrip(sync, CalendarEvent.class)).isEqualTo(sync);
        }

        @Test
        void domainHelperMethodsDoNotLeakIntoTheWireFormat() {
            Instant start = Instant.parse("2026-12-03T17:00:00Z");
            CalendarEntryChanged entry = CalendarEntryChanged.of("toi",
                    new IcsParser.Entry("uid-1", "Dentiste", start, start.plusSeconds(3600), false));

            assertThat(tree(entry).propertyNames())
                    .containsExactlyInAnyOrder("type", "eventId", "owner", "uid", "summary", "start", "end", "allDay");
        }

        private <T> T roundTrip(T event, Class<? super T> baseType) {
            @SuppressWarnings("unchecked")
            T read = (T) read(PLAIN_JACKSON_DEFAULTS_WITH_OUR_MIXINS.writeValueAsString(event), baseType);
            return read;
        }
    }

    @Nested
    class PayloadsThatNoRetryWillFix {

        @ParameterizedTest
        @ValueSource(strings = {
                "not json at all",
                "{\"eventId\":\"11111111-1111-1111-1111-111111111111\",\"type\":\"RENAMED\",\"taskId\":\"22222222-2222-2222-2222-222222222222\"}",
                "{\"eventId\":\"11111111-1111-1111-1111-111111111111\",\"taskId\":\"22222222-2222-2222-2222-222222222222\"}",
                "[]"})
        void unknownOrMissingTaskTypeIsRejected(String payload) {
            assertThatThrownBy(() -> read(payload, TaskEvent.class)).isInstanceOf(InvalidEventException.class);
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "{\"eventId\":\"11111111-1111-1111-1111-111111111111\",\"type\":\"PRESENCE_REMOVED\",\"person\":\"toi\"}",
                "{\"eventId\":\"11111111-1111-1111-1111-111111111111\",\"type\":null,\"person\":\"toi\"}",
                "{\"eventId\":\"11111111-1111-1111-1111-111111111111\",\"person\":\"toi\"}"})
        void unknownOrMissingPlanningTypeIsRejected(String payload) {
            assertThatThrownBy(() -> read(payload, PlanningEvent.class)).isInstanceOf(InvalidEventException.class);
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "illisible-1234",
                "{\"type\":\"ENTRY_DELETED\",\"eventId\":\"11111111-1111-1111-1111-111111111111\",\"owner\":\"toi\"}"})
        void unknownCalendarTypeIsRejectedEvenThoughAMissingOneIsTolerated(String payload) {
            assertThatThrownBy(() -> read(payload, CalendarEvent.class)).isInstanceOf(InvalidEventException.class);
        }
    }
}
