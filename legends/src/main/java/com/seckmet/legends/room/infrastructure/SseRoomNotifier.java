package com.seckmet.legends.room.infrastructure;

import com.seckmet.legends.room.application.RoomNotifier;
import com.seckmet.legends.room.application.RoomView;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Temps réel par Server-Sent Events : le serveur pousse, les actions passent par l'API REST. */
@Component
public class SseRoomNotifier implements RoomNotifier {

    private final Map<String, List<SseEmitter>> emittersByToken = new ConcurrentHashMap<>();

    public SseEmitter open(String playerToken, Runnable onClose) {
        SseEmitter emitter = new SseEmitter(0L);
        AtomicBoolean closed = new AtomicBoolean();
        Runnable close = () -> {
            if (closed.compareAndSet(false, true)) {
                remove(playerToken, emitter);
                onClose.run();
            }
        };
        emitter.onCompletion(close);
        emitter.onError(e -> close.run());
        emittersByToken.compute(playerToken, (token, emitters) -> {
            List<SseEmitter> list = emitters == null ? new CopyOnWriteArrayList<>() : emitters;
            list.add(emitter);
            return list;
        });
        return emitter;
    }

    @Override
    public void send(String playerToken, RoomView view) {
        for (SseEmitter emitter : emittersByToken.getOrDefault(playerToken, List.of())) {
            trySend(emitter, SseEmitter.event().data(view, MediaType.APPLICATION_JSON));
        }
    }

    @Override
    public void close(String playerToken) {
        List<SseEmitter> emitters = emittersByToken.remove(playerToken);
        if (emitters != null) {
            emitters.forEach(SseEmitter::complete);
        }
    }

    /** Garde la connexion ouverte et détecte les téléphones partis. */
    @Scheduled(fixedDelay = 10_000)
    void heartbeat() {
        emittersByToken.values().forEach(emitters ->
                emitters.forEach(emitter -> trySend(emitter, SseEmitter.event().comment("ping"))));
    }

    private void remove(String playerToken, SseEmitter emitter) {
        emittersByToken.computeIfPresent(playerToken, (token, emitters) -> {
            emitters.remove(emitter);
            return emitters.isEmpty() ? null : emitters;
        });
    }

    private static void trySend(SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException | IllegalStateException e) {
            // Connexion perdue : Tomcat appelle ensuite onError / onCompletion, qui font le ménage.
        }
    }
}
