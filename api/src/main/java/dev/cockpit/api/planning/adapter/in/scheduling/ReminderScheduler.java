package dev.cockpit.api.planning.adapter.in.scheduling;

import dev.cockpit.api.planning.application.ReminderService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class ReminderScheduler {

    private final ReminderService reminders;

    ReminderScheduler(ReminderService reminders) {
        this.reminders = reminders;
    }

    @Scheduled(fixedDelay = 60_000)
    void republishEveryMinuteDuplicatesAreDroppedDownstream() {
        reminders.publishRemindersForAppointmentsStartingWithinTheHour();
    }
}
