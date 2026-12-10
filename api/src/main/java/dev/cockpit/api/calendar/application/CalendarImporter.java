package dev.cockpit.api.calendar.application;

import dev.cockpit.api.calendar.adapter.out.http.FeedFetcher;
import dev.cockpit.api.calendar.domain.CalendarEvent;
import dev.cockpit.api.calendar.domain.CalendarFeedSynced;
import dev.cockpit.api.calendar.domain.IcsParser;

import dev.cockpit.api.security.CockpitProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class CalendarImporter {

    private static final Logger log = LoggerFactory.getLogger(CalendarImporter.class);
    private static final ZoneId ZONE = ZoneId.of("Europe/Paris");

    private final CockpitProperties properties;
    private final FeedFetcher fetcher;
    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    public CalendarImporter(CockpitProperties properties, FeedFetcher fetcher,
                            KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.properties = properties;
        this.fetcher = fetcher;
        this.kafka = kafka;
        this.json = json;
    }

    @Scheduled(initialDelay = 10_000, fixedDelay = 600_000)
    public void importAll() {
        log.info("Import des agendas : {} agenda(s) configuré(s)", properties.calendars().size());
        if (properties.calendars().isEmpty()) {
            log.warn("Aucun agenda configuré : les variables COCKPIT_CALENDARS_0_OWNER et _URL sont absentes");
        }
        Instant from = Instant.now().minus(Duration.ofDays(1));
        Instant to = Instant.now().plus(Duration.ofDays(28));
        for (CockpitProperties.Feed feed : properties.calendars()) {
            try {
                String ics = fetcher.fetch(feed.url());
                if (!ics.contains("BEGIN:VCALENDAR")) {
                    // Une page d'erreur servie avec un code 200 ne doit pas vider l'agenda.
                    throw new IllegalStateException("la réponse n'est pas un agenda");
                }
                List<String> uids = new ArrayList<>();
                for (IcsParser.Entry entry : IcsParser.parse(ics, ZONE, from, to)) {
                    CalendarEvent event = CalendarEvent.of(feed.owner(), entry);
                    kafka.send(CalendarEvent.TOPIC, feed.owner(), json.writeValueAsString(event));
                    uids.add(entry.uid());
                }
                // Après tous les rendez-vous, et confirmé : la projection peut supprimer ce qui a disparu.
                kafka.send(CalendarEvent.TOPIC, feed.owner(),
                        json.writeValueAsString(CalendarFeedSynced.of(feed.owner(), from, to, uids))).get(10, TimeUnit.SECONDS);
                log.info("Agenda de {} : {} rendez-vous publiés", feed.owner(), uids.size());
            } catch (Exception e) {
                // Un agenda injoignable ne doit pas empêcher l'import des autres. On réessaiera dans dix minutes.
                log.warn("Agenda de {} injoignable : {}", feed.owner(), e.getMessage());
            }
        }
    }
}