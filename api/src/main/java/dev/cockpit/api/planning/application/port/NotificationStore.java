package dev.cockpit.api.planning.application.port;

import dev.cockpit.api.planning.domain.Notification;
import dev.cockpit.api.planning.domain.Reminder;

import java.util.List;

public interface NotificationStore {

    boolean saveIfNew(Reminder reminder);

    List<Notification> latest();
}
