package dev.cockpit.api;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base des tests d'intégration : un PostgreSQL et un Kafka démarrés une seule fois pour toutes les classes
 * qui en héritent, et un contexte Spring partagé (même configuration, donc mis en cache).
 */
@SpringBootTest
public abstract class IntegrationTest {

    @ServiceConnection
    protected static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @ServiceConnection
    protected static final KafkaContainer kafka = new KafkaContainer("apache/kafka:3.9.1");

    static {
        postgres.start();
        kafka.start();
    }
}
