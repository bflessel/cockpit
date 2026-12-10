package dev.cockpit.api.assistant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

/** Appelé avant chaque appel au modèle. Lève une exception si l'appel n'est pas autorisé. */
public interface AiGuard {

    void check(String person);

    @Component
    class Jdbc implements AiGuard {

        private final JdbcClient jdbc;
        private final boolean enabled;
        private final int dailyLimit;

        Jdbc(JdbcClient jdbc,
             @Value("${cockpit.ai.enabled:true}") boolean enabled,
             @Value("${cockpit.ai.daily-limit:50}") int dailyLimit) {
            this.jdbc = jdbc;
            this.enabled = enabled;
            this.dailyLimit = dailyLimit;
        }

        @Override
        public void check(String person) {
            if (!enabled) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "L'assistant est désactivé");
            }
            int calls = jdbc.sql("""
                    insert into ai_usage (day, person, calls) values (:day, :person, 1)
                    on conflict (day, person) do update set calls = ai_usage.calls + 1
                    returning calls
                    """)
                    .param("day", LocalDate.now()).param("person", person)
                    .query(Integer.class).single();
            if (calls > dailyLimit) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Limite quotidienne atteinte");
            }
        }
    }
}