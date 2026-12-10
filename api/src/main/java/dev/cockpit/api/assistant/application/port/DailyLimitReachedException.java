package dev.cockpit.api.assistant.application.port;

public class DailyLimitReachedException extends RuntimeException {

    public DailyLimitReachedException() {
        super("Limite quotidienne atteinte");
    }
}
