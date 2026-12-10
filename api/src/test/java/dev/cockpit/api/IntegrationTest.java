package dev.cockpit.api;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
public abstract class IntegrationTest {

    @ServiceConnection
    protected static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @ServiceConnection
    protected static final KafkaContainer kafka = new KafkaContainer("apache/kafka:3.9.1");

    static {
        startedOnceForEveryTestClassSoTheSpringContextIsCached();
    }

    private static void startedOnceForEveryTestClassSoTheSpringContextIsCached() {
        postgres.start();
        kafka.start();
    }
}
