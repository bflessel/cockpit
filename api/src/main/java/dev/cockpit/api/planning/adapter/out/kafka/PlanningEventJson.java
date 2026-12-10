package dev.cockpit.api.planning.adapter.out.kafka;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import dev.cockpit.api.planning.domain.PlanningEvent;
import dev.cockpit.api.planning.domain.PresenceSet;
import dev.cockpit.api.planning.domain.Reminder;
import dev.cockpit.api.planning.domain.UnavailabilityAdded;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class PlanningEventJson implements JsonMapperBuilderCustomizer {

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
    @JsonSubTypes({
            @JsonSubTypes.Type(value = PresenceSet.class, name = "PRESENCE_SET"),
            @JsonSubTypes.Type(value = UnavailabilityAdded.class, name = "UNAVAILABLE_ADDED")})
    private interface PlanningEventMixIn {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private interface LegacyNullFieldsAreIgnored {}

    @Override
    public void customize(JsonMapper.Builder builder) {
        builder.addMixIn(PlanningEvent.class, PlanningEventMixIn.class)
               .addMixIn(PresenceSet.class, LegacyNullFieldsAreIgnored.class)
               .addMixIn(UnavailabilityAdded.class, LegacyNullFieldsAreIgnored.class)
               .addMixIn(Reminder.class, LegacyNullFieldsAreIgnored.class);
    }
}
