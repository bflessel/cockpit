package dev.cockpit.api.planning.application;

import dev.cockpit.api.calendar.application.CalendarQueries;
import dev.cockpit.api.calendar.domain.CalendarEntry;
import dev.cockpit.api.planning.application.port.NotificationStore;
import dev.cockpit.api.planning.application.port.ReminderPublisher;
import dev.cockpit.api.planning.domain.Notification;
import dev.cockpit.api.planning.domain.Reminder;
import dev.cockpit.api.shared.ChangeNotifier;
import dev.cockpit.api.shared.Zones;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
public class ReminderService {

    static final String LIVE_TOPIC = "notifications";
    private static final Duration LOOK_AHEAD = Duration.ofMinutes(60);
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm").withZone(Zones.PARIS);

    private final CalendarQueries calendar;
    private final ReminderPublisher publisher;
    private final NotificationStore notifications;
    private final ChangeNotifier notifier;
    private final Clock clock;

    public ReminderService(CalendarQueries calendar, ReminderPublisher publisher, NotificationStore notifications,
                           ChangeNotifier notifier, Clock clock) {
        this.calendar = calendar;
        this.publisher = publisher;
        this.notifications = notifications;
        this.notifier = notifier;
        this.clock = clock;
    }

    public void publishRemindersForAppointmentsStartingWithinTheHour() {
        Instant now = clock.instant();
        for (CalendarEntry entry : calendar.between(now, now.plus(LOOK_AHEAD))) {
            if (entry.allDay() || entry.start().isBefore(now)) continue;
            String message = entry.owner() + " : « " + entry.summary() + " » à " + HOUR.format(entry.start());
            publisher.publish(entry.owner(), new Reminder(sameIdForSameAppointmentToAvoidDuplicates(entry), message));
        }
    }

    private static UUID sameIdForSameAppointmentToAvoidDuplicates(CalendarEntry entry) {
        return UUID.nameUUIDFromBytes(("rappel|" + entry.owner() + "|" + entry.uid() + "|" + entry.start())
                .getBytes(StandardCharsets.UTF_8));
    }

    @Transactional
    public boolean recordOnce(Reminder reminder) {
        if (!notifications.saveIfNew(reminder)) return false;
        notifier.changed(LIVE_TOPIC);
        return true;
    }

    @Transactional(readOnly = true)
    public List<Notification> latest() {
        return notifications.latest();
    }
}
