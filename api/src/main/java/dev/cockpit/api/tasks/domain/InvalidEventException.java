package dev.cockpit.api.tasks.domain;

/** Un événement qu'aucune nouvelle tentative ne réparera. */
public class InvalidEventException extends RuntimeException {

    public InvalidEventException(String message) {
        super(message);
    }

    public InvalidEventException(String message, Throwable cause) {
        super(message, cause);
    }
}