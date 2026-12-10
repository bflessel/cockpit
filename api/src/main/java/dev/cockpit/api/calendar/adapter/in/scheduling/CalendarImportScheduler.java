package dev.cockpit.api.calendar.adapter.in.scheduling;

import dev.cockpit.api.calendar.application.CalendarImporter;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class CalendarImportScheduler {

    private final CalendarImporter importer;

    CalendarImportScheduler(CalendarImporter importer) {
        this.importer = importer;
    }

    @Scheduled(initialDelay = 10_000, fixedDelay = 600_000)
    void importEveryTenMinutes() {
        importer.importAll();
    }
}
