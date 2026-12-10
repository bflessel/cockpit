package dev.cockpit.api.live;

import org.postgresql.PGConnection;
import org.postgresql.PGNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Prévient les navigateurs qu'une liste a changé.
 * <p>
 * Le signal passe par PostgreSQL (NOTIFY / LISTEN) et pas par la mémoire : avec plusieurs replicas, l'événement
 * Kafka n'est consommé que par l'un d'eux, alors que les navigateurs sont connectés à tous. Chaque replica écoute
 * le canal et relaie à ses propres navigateurs. Envoyé dans une transaction, le signal ne part qu'au commit :
 * un navigateur ne recharge jamais avant que la donnée soit visible.
 */
@Component
public class LiveHub implements SmartLifecycle {

    static final String CHANNEL = "cockpit_live";
    private static final Logger log = LoggerFactory.getLogger(LiveHub.class);

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final JdbcClient jdbc;
    private final DataSource dataSource;
    private final AtomicLong received = new AtomicLong();
    private volatile boolean running;
    private Thread listener;

    public LiveHub(JdbcClient jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.dataSource = dataSource;
    }

    public SseEmitter connect() {
        SseEmitter emitter = new SseEmitter(0L);          // pas de délai d'expiration côté serveur
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(error -> emitters.remove(emitter));
        return emitter;
    }

    /** Signale à tous les replicas que « topic » a changé. Dans une transaction : au moment du commit. */
    public void broadcast(String topic) {
        jdbc.sql("select pg_notify('" + CHANNEL + "', :topic)").param("topic", topic).query().listOfRows();
    }

    /** Nombre de signaux reçus par ce replica depuis son démarrage. */
    long received() {
        return received.get();
    }

    /** Un commentaire toutes les 25 s : sans trafic, les proxys (Traefik, nginx) coupent la connexion. */
    @Scheduled(fixedRate = 25_000)
    void heartbeat() {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (Exception e) {
                emitters.remove(emitter);
            }
        }
    }

    private void relay(String topic) {
        received.incrementAndGet();
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("changed").data(topic));
            } catch (Exception e) {
                emitters.remove(emitter);                  // navigateur fermé
            }
        }
    }

    /** Une connexion dédiée qui écoute le canal. Si elle tombe, on se reconnecte et on fait tout recharger. */
    private void listen() {
        boolean firstConnection = true;
        while (running) {
            try (Connection connection = dataSource.getConnection()) {
                connection.setAutoCommit(true);
                try (Statement st = connection.createStatement()) {
                    st.execute("LISTEN " + CHANNEL);
                }
                if (!firstConnection) relay("all");        // des signaux ont pu être perdus pendant la coupure
                firstConnection = false;
                PGConnection pg = connection.unwrap(PGConnection.class);
                while (running) {
                    PGNotification[] notifications = pg.getNotifications(5_000);
                    if (notifications == null) continue;
                    for (PGNotification n : notifications) relay(n.getParameter());
                }
            } catch (Exception e) {
                if (!running) return;
                log.warn("Écoute du canal {} interrompue : {}. Nouvel essai dans 2 s.", CHANNEL, e.getMessage());
                try {
                    Thread.sleep(2_000);
                } catch (InterruptedException interrupted) {
                    return;
                }
            }
        }
    }

    @Override
    public void start() {
        running = true;
        listener = Thread.ofVirtual().name("live-listener").start(this::listen);
    }

    @Override
    public void stop() {
        running = false;
        if (listener != null) listener.interrupt();
        emitters.forEach(SseEmitter::complete);
    }

    @Override
    public boolean isRunning() {
        return running;
    }
}
