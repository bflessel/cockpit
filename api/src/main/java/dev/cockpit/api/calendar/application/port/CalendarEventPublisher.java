package dev.cockpit.api.calendar.application.port;

import dev.cockpit.api.calendar.domain.CalendarEvent;

public interface CalendarEventPublisher {

    void publish(CalendarEvent event);

    void publishAndWaitForAcknowledgement(CalendarEvent event);
}
