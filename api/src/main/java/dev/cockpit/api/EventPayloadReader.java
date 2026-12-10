package dev.cockpit.api;

import dev.cockpit.api.shared.InvalidEventException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class EventPayloadReader {

    private final JsonMapper json;

    public EventPayloadReader(JsonMapper json) {
        this.json = json;
    }

    public <T> T readOrRejectWithoutRetry(String payload, Class<T> type) {
        try {
            return json.readValue(payload, type);
        } catch (Exception e) {
            throw new InvalidEventException("Unreadable " + type.getSimpleName() + " payload", e);
        }
    }
}
