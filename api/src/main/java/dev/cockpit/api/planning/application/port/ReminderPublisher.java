package dev.cockpit.api.planning.application.port;

import dev.cockpit.api.planning.domain.Reminder;

public interface ReminderPublisher {

    void publish(String person, Reminder reminder);
}
