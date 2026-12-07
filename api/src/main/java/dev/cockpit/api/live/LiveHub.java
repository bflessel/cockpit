package dev.cockpit.api.live;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class LiveHub {

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    public SseEmitter connect() {
        SseEmitter emitter = new SseEmitter(0L);          // pas de délai d'expiration côté serveur
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(error -> emitters.remove(emitter));
        return emitter;
    }

    public void broadcast(String topic) {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("changed").data(topic));
            } catch (Exception e) {
                emitters.remove(emitter);                  // navigateur fermé
            }
        }
    }
}