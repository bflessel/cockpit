package dev.cockpit.api.live;

import dev.cockpit.api.shared.ChangeNotifier;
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

@Component
public class LiveHub implements ChangeNotifier, SmartLifecycle {

    static final String CHANNEL = "cockpit_live";
    private static final String EVERYTHING_CHANGED = "all";
    private static final long NO_SERVER_SIDE_TIMEOUT = 0L;
    private static final int NOTIFICATION_POLL_MILLIS = 5_000;
    private static final long RECONNECT_DELAY_MILLIS = 2_000;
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
        SseEmitter emitter = new SseEmitter(NO_SERVER_SIDE_TIMEOUT);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(error -> emitters.remove(emitter));
        return emitter;
    }

    @Override
    public void changed(String topic) {
        notifyEveryReplicaWhenTransactionCommits(topic);
    }

    private void notifyEveryReplicaWhenTransactionCommits(String topic) {
        jdbc.sql("select pg_notify('" + CHANNEL + "', :topic)").param("topic", topic).query().listOfRows();
    }

    long received() {
        return received.get();
    }

    @Scheduled(fixedRate = 25_000)
    void keepIdleConnectionsOpenThroughProxies() {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (Exception closedBrowser) {
                emitters.remove(emitter);
            }
        }
    }

    private void relayToConnectedBrowsers(String topic) {
        received.incrementAndGet();
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("changed").data(topic));
            } catch (Exception closedBrowser) {
                emitters.remove(emitter);
            }
        }
    }

    private void listenUntilStopped() {
        boolean firstConnection = true;
        while (running) {
            try (Connection connection = dataSource.getConnection()) {
                connection.setAutoCommit(true);
                try (Statement st = connection.createStatement()) {
                    st.execute("LISTEN " + CHANNEL);
                }
                boolean signalsMayHaveBeenLostWhileDisconnected = !firstConnection;
                if (signalsMayHaveBeenLostWhileDisconnected) relayToConnectedBrowsers(EVERYTHING_CHANGED);
                firstConnection = false;
                PGConnection pg = connection.unwrap(PGConnection.class);
                while (running) {
                    PGNotification[] notifications = pg.getNotifications(NOTIFICATION_POLL_MILLIS);
                    if (notifications == null) continue;
                    for (PGNotification n : notifications) relayToConnectedBrowsers(n.getParameter());
                }
            } catch (Exception e) {
                if (!running) return;
                log.warn("Listening on channel {} interrupted: {}. Retrying in 2 s.", CHANNEL, e.getMessage());
                try {
                    Thread.sleep(RECONNECT_DELAY_MILLIS);
                } catch (InterruptedException interrupted) {
                    return;
                }
            }
        }
    }

    @Override
    public void start() {
        running = true;
        listener = Thread.ofVirtual().name("live-listener").start(this::listenUntilStopped);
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
