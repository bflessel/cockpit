package dev.cockpit.api.calendar.domain;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

public record CalendarEvent(UUID eventId, String owner, String uid, String summary,
                            Instant start, Instant end, boolean allDay) {

    public static final String TOPIC = "cockpit.calendar";

    public static CalendarEvent of(String owner, IcsParser.Entry entry) {
        // Même contenu, même identifiant : c'est ce qui rend l'import rejouable sans doublon.
        String content = owner + "|" + entry.uid() + "|" + entry.summary() + "|" + entry.start() + "|" + entry.end();
        UUID id = UUID.nameUUIDFromBytes(content.getBytes(StandardCharsets.UTF_8));
        return new CalendarEvent(id, owner, entry.uid(), entry.summary(), entry.start(), entry.end(), entry.allDay());
    }
}