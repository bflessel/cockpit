package dev.cockpit.api.assistant.application.port;

public interface AiGuard {

    void checkCallIsAllowed(String person);
}
