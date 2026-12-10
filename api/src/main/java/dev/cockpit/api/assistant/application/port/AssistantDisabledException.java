package dev.cockpit.api.assistant.application.port;

public class AssistantDisabledException extends RuntimeException {

    public AssistantDisabledException() {
        super("L'assistant est désactivé");
    }
}
