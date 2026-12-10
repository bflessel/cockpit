package dev.cockpit.api.tasks.adapter.out.kafka;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import dev.cockpit.api.tasks.domain.TaskCompleted;
import dev.cockpit.api.tasks.domain.TaskCreated;
import dev.cockpit.api.tasks.domain.TaskEvent;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class TaskEventJson implements JsonMapperBuilderCustomizer {

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
    @JsonSubTypes({
            @JsonSubTypes.Type(value = TaskCreated.class, name = "CREATED"),
            @JsonSubTypes.Type(value = TaskCompleted.class, name = "COMPLETED")})
    private interface TaskEventMixIn {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private interface LegacyNullFieldsAreIgnored {}

    @Override
    public void customize(JsonMapper.Builder builder) {
        builder.addMixIn(TaskEvent.class, TaskEventMixIn.class)
               .addMixIn(TaskCreated.class, LegacyNullFieldsAreIgnored.class)
               .addMixIn(TaskCompleted.class, LegacyNullFieldsAreIgnored.class);
    }
}
