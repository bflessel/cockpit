package dev.cockpit.api.calendar.domain;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

public record CalendarEntryChanged(UUID eventId, String owner, String uid, String summary,
                                   Instant start, Instant end, boolean allDay) implements CalendarEvent {

    public static CalendarEntryChanged of(String owner, IcsParser.Entry entry) {
        return new CalendarEntryChanged(sameIdForSameContentSoReimportIsIdempotent(owner, entry),
                owner, entry.uid(), entry.summary(), entry.start(), entry.end(), entry.allDay());
    }

    private static UUID sameIdForSameContentSoReimportIsIdempotent(String owner, IcsParser.Entry entry) {
        String content = owner + "|" + entry.uid() + "|" + entry.summary() + "|" + entry.start() + "|" + entry.end();
        return UUID.nameUUIDFromBytes(content.getBytes(StandardCharsets.UTF_8));
    }

    public boolean hasAllRequiredFields() {
        return owner != null && uid != null && start != null && end != null;
    }

    public CalendarEntry toEntry() {
        return new CalendarEntry(owner, uid, summary, start, end, allDay);
    }
}
