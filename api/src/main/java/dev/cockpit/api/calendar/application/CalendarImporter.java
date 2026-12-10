package dev.cockpit.api.calendar.application;

import dev.cockpit.api.calendar.application.port.CalendarEventPublisher;
import dev.cockpit.api.calendar.application.port.FeedFetcher;
import dev.cockpit.api.calendar.domain.CalendarEntryChanged;
import dev.cockpit.api.calendar.domain.CalendarFeedSynced;
import dev.cockpit.api.calendar.domain.IcsParser;
import dev.cockpit.api.security.CockpitProperties;
import dev.cockpit.api.shared.Zones;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class CalendarImporter {

    private static final Logger log = LoggerFactory.getLogger(CalendarImporter.class);
    private static final Duration IMPORT_WINDOW_PAST = Duration.ofDays(1);
    private static final Duration IMPORT_WINDOW_FUTURE = Duration.ofDays(28);
    private static final String ICS_MARKER = "BEGIN:VCALENDAR";

    private final CockpitProperties properties;
    private final FeedFetcher fetcher;
    private final CalendarEventPublisher publisher;

    public CalendarImporter(CockpitProperties properties, FeedFetcher fetcher, CalendarEventPublisher publisher) {
        this.properties = properties;
        this.fetcher = fetcher;
        this.publisher = publisher;
    }

    public void importAll() {
        log.info("Importing calendars: {} calendar(s) configured", properties.calendars().size());
        if (properties.calendars().isEmpty()) {
            log.warn("No calendar configured: COCKPIT_CALENDARS_0_OWNER and _URL are missing");
        }
        Instant from = Instant.now().minus(IMPORT_WINDOW_PAST);
        Instant to = Instant.now().plus(IMPORT_WINDOW_FUTURE);
        for (CockpitProperties.Feed feed : properties.calendars()) {
            importFeedWithoutBlockingTheOthers(feed, from, to);
        }
    }

    private void importFeedWithoutBlockingTheOthers(CockpitProperties.Feed feed, Instant from, Instant to) {
        try {
            String ics = fetcher.fetch(feed.url());
            rejectErrorPageServedWithStatus200(ics);
            List<String> uids = new ArrayList<>();
            for (IcsParser.Entry entry : IcsParser.parse(ics, Zones.PARIS, from, to)) {
                publisher.publish(CalendarEntryChanged.of(feed.owner(), entry));
                uids.add(entry.uid());
            }
            publisher.publishAndWaitForAcknowledgement(CalendarFeedSynced.of(feed.owner(), from, to, uids));
            log.info("Calendar of {}: {} entries published", feed.owner(), uids.size());
        } catch (Exception e) {
            log.warn("Calendar of {} unreachable, retrying at next import: {}", feed.owner(), e.getMessage());
        }
    }

    private static void rejectErrorPageServedWithStatus200(String ics) {
        if (!ics.contains(ICS_MARKER)) {
            throw new IllegalStateException("the response is not a calendar");
        }
    }
}
