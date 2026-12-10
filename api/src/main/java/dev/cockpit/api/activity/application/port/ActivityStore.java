package dev.cockpit.api.activity.application.port;

import dev.cockpit.api.activity.domain.ActivityLine;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ActivityStore {

    Optional<String> titleOfCreatedTask(UUID taskId);

    boolean appendIfNew(UUID eventId, UUID taskId, ActivityLine line);

    List<ActivityLine> latest();
}
