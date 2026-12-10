package dev.cockpit.api.planning.application.port;

import dev.cockpit.api.planning.domain.PlanningEvent;

public interface PlanningEventPublisher {

    void publishAndWaitForAcknowledgement(PlanningEvent event);
}
