package dev.cockpit.api.live;

import dev.cockpit.api.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.sql.DriverManager;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class LiveHubTest extends IntegrationTest {

    @Autowired LiveHub hub;

    @Test
    void unSignalEnvoyeParUnAutreReplicaArriveIci() throws Exception {
        await().atMost(Duration.ofSeconds(10)).until(hub::isRunning);
        long before = hub.received();

        // Un autre replica, c'est une autre connexion à la même base : on la simule.
        try (var other = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             var st = other.createStatement()) {
            await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
                st.execute("select pg_notify('" + LiveHub.CHANNEL + "', 'tasks')");
                assertThat(hub.received()).isGreaterThan(before);
            });
        }
    }

    @Test
    void unSignalEnvoyeDansUneTransactionAnnuleeNePartPas() throws Exception {
        await().atMost(Duration.ofSeconds(10)).until(hub::isRunning);
        try (var other = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             var st = other.createStatement()) {
            st.execute("select pg_notify('" + LiveHub.CHANNEL + "', 'warmup')");
            await().atMost(Duration.ofSeconds(10)).until(() -> hub.received() > 0);
            Thread.sleep(500);
            long before = hub.received();

            other.setAutoCommit(false);
            st.execute("select pg_notify('" + LiveHub.CHANNEL + "', 'tasks')");
            other.rollback();

            Thread.sleep(1_000);
            assertThat(hub.received()).isEqualTo(before);
        }
    }
}
