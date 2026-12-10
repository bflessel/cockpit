package dev.cockpit.api.calendar.application;

import dev.cockpit.api.calendar.adapter.out.http.FeedFetcher;
import dev.cockpit.api.calendar.domain.CalendarEvent;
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
                int published = 0;
                for (IcsParser.Entry entry : IcsParser.parse(fetcher.fetch(feed.url()), ZONE)) {
                    if (entry.end().isBefore(from) || entry.start().isAfter(to)) continue;
                    CalendarEvent event = CalendarEvent.of(feed.owner(), entry);
                    kafka.send(CalendarEvent.TOPIC, feed.owner(), json.writeValueAsString(event));
                    published++;
                }
                log.info("Agenda de {} : {} rendez-vous publiés", feed.owner(), published);
            } catch (Exception e) {
                // Un agenda injoignable ne doit pas empêcher l'import des autres. On réessaiera dans dix minutes.
                log.warn("Agenda de {} injoignable : {}", feed.owner(), e.getMessage());
            }
        }
    }
}