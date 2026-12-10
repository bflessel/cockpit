package dev.cockpit.api.assistant.adapter.out.jdbc;

import dev.cockpit.api.assistant.application.port.AiGuard;
import dev.cockpit.api.assistant.application.port.AssistantDisabledException;
import dev.cockpit.api.assistant.application.port.DailyLimitReachedException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
class JdbcAiGuard implements AiGuard {

    private final JdbcClient jdbc;
    private final boolean enabled;
    private final int dailyLimit;

    JdbcAiGuard(JdbcClient jdbc,
                @Value("${cockpit.ai.enabled:true}") boolean enabled,
                @Value("${cockpit.ai.daily-limit:50}") int dailyLimit) {
        this.jdbc = jdbc;
        this.enabled = enabled;
        this.dailyLimit = dailyLimit;
    }

    @Override
    public void checkCallIsAllowed(String person) {
        if (!enabled) {
            throw new AssistantDisabledException();
        }
        if (countThisCallAndReturnTodaysTotal(person) > dailyLimit) {
            throw new DailyLimitReachedException();
        }
    }

    private int countThisCallAndReturnTodaysTotal(String person) {
        return jdbc.sql("""
                insert into ai_usage (day, person, calls) values (:day, :person, 1)
                on conflict (day, person) do update set calls = ai_usage.calls + 1
                returning calls
                """)
                .param("day", LocalDate.now()).param("person", person)
                .query(Integer.class).single();
    }
}
