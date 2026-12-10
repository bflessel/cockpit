package dev.cockpit.api.calendar.adapter.out.kafka;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import dev.cockpit.api.calendar.domain.CalendarEntryChanged;
import dev.cockpit.api.calendar.domain.CalendarEvent;
import dev.cockpit.api.calendar.domain.CalendarFeedSynced;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.stereotype.Component;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.deser.DeserializationProblemHandler;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.TypeIdResolver;

@Component
public class CalendarEventJson implements JsonMapperBuilderCustomizer {

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
    @JsonSubTypes({
            @JsonSubTypes.Type(value = CalendarEntryChanged.class, name = "ENTRY_CHANGED"),
            @JsonSubTypes.Type(value = CalendarFeedSynced.class, name = "FEED_SYNCED")})
    private interface CalendarEventMixIn {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private interface UnknownFieldsAreIgnored {}

    static final class LegacyEntryWithoutTypeIsEntryChanged extends DeserializationProblemHandler {

        @Override
        public JavaType handleMissingTypeId(DeserializationContext ctxt, JavaType baseType,
                                            TypeIdResolver idResolver, String failureMsg) {
            return baseType.hasRawClass(CalendarEvent.class) ? ctxt.constructType(CalendarEntryChanged.class) : null;
        }
    }

    @Override
    public void customize(JsonMapper.Builder builder) {
        builder.addMixIn(CalendarEvent.class, CalendarEventMixIn.class)
               .addMixIn(CalendarEntryChanged.class, UnknownFieldsAreIgnored.class)
               .addMixIn(CalendarFeedSynced.class, UnknownFieldsAreIgnored.class)
               .addHandler(new LegacyEntryWithoutTypeIsEntryChanged());
    }
}
