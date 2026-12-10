package dev.cockpit.api.calendar.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Publié après l'import complet d'un agenda : voici tous les rendez-vous de la fenêtre [from, to].
 * Ce qui n'est pas dans la liste a été supprimé de l'agenda d'origine.
 * Même clé Kafka (le propriétaire) que les rendez-vous : il arrive après eux, dans la même partition.
 */
public record CalendarFeedSynced(String type, UUID eventId, String owner, Instant from, Instant to, List<String> uids) {

    public static final String TYPE = "FEED_SYNCED";

    public static CalendarFeedSynced of(String owner, Instant from, Instant to, List<String> uids) {
        return new CalendarFeedSynced(TYPE, UUID.randomUUID(), owner, from, to, List.copyOf(uids));
    }
}
