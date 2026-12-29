package com.seckmet.legends.room.application;

import com.seckmet.legends.room.domain.ChallengeDeck;
import com.seckmet.legends.room.domain.GameException;
import com.seckmet.legends.room.domain.GameSettings;
import com.seckmet.legends.room.domain.ImageBank;
import com.seckmet.legends.room.domain.Player;
import com.seckmet.legends.room.domain.Room;
import com.seckmet.legends.room.domain.RoundImage;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Les salons vivent en mémoire : ils disparaissent au redémarrage du serveur. */
@Service
public class RoomService {

    private static final Logger log = LoggerFactory.getLogger(RoomService.class);
    private static final int MAX_ROOMS = 1_000;
    private static final long ROOM_TTL_MS = Duration.ofHours(2).toMillis();
    /** Sans I, L, O : trop faciles à confondre en soirée. */
    private static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ";
    private static final int CODE_LENGTH = 4;

    private final Map<String, Room> rooms = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final ImageBank images;
    private final ChallengeDeck challenges;
    private final RoomNotifier notifier;

    public RoomService(ImageBank images, ChallengeDeck challenges, RoomNotifier notifier) {
        this.images = images;
        this.challenges = challenges;
        this.notifier = notifier;
    }

    public PlayerSession create(String playerName) {
        if (rooms.size() >= MAX_ROOMS) {
            throw new GameException("Trop de salons sont ouverts, réessaie plus tard.");
        }
        while (true) {
            Room room = new Room(newCode(), random, challenges.all(), now());
            Player host = room.join(playerName, now());
            if (rooms.putIfAbsent(room.code(), room) == null) {
                return new PlayerSession(room.code(), host.id(), host.token());
            }
        }
    }

    public PlayerSession join(String code, String playerName) {
        Room room = room(code);
        synchronized (room) {
            Player player = room.join(playerName, now());
            broadcast(room);
            return new PlayerSession(room.code(), player.id(), player.token());
        }
    }

    public RoomView view(String code, String token) {
        Room room = room(code);
        synchronized (room) {
            return RoomView.of(room, player(room, token), now());
        }
    }

    public void connected(String code, String token) {
        act(code, token, (room, id) -> room.connect(id, now()));
    }

    public void disconnected(String code, String token) {
        Room room = rooms.get(normalize(code));
        if (room == null) {
            return;
        }
        synchronized (room) {
            room.findByToken(token).ifPresent(player -> {
                room.disconnect(player.id(), now());
                broadcast(room);
            });
        }
    }

    public void leave(String code, String token) {
        act(code, token, (room, id) -> room.leave(id, now()));
        notifier.close(token);
    }

    public void kick(String code, String token, String targetId) {
        Room room = room(code);
        String targetToken;
        synchronized (room) {
            targetToken = room.players().stream().filter(p -> p.id().equals(targetId)).findFirst()
                    .map(Player::token).orElseThrow(() -> new GameException("Ce joueur n'est plus dans le salon."));
            room.kick(player(room, token).id(), targetId, now());
            broadcast(room);
        }
        notifier.close(targetToken);
    }

    public void changeSettings(String code, String token, GameSettings settings) {
        act(code, token, (room, id) -> room.changeSettings(id, settings, now()));
    }

    /** Lance la partie, ou la manche suivante, ou l'écran final après la dernière manche. */
    public void next(String code, String token, String stage) {
        Room room = room(code);
        synchronized (room) {
            String id = player(room, token).id();
            if (!room.stage().equals(stage)) {
                return;
            }
            room.checkCanStartRound(id);
            if (room.round() > 0 && room.round() >= room.settings().rounds()) {
                room.finish(id, now());
                broadcast(room);
                return;
            }
        }
        // Appel réseau possible : jamais en tenant le verrou du salon.
        RoundImage image = images.next();
        actAt(code, token, stage, (r, id) -> r.startRound(id, image, now()));
    }

    public void openWheel(String code, String token, String stage) {
        actAt(code, token, stage, (room, id) -> room.openWheel(id, now()));
    }

    public void spin(String code, String token) {
        act(code, token, (room, id) -> room.spin(id, now()));
    }

    public void giveChallenge(String code, String token, String targetId) {
        act(code, token, (room, id) -> room.giveChallenge(id, targetId, now()));
    }

    public void finish(String code, String token, String stage) {
        actAt(code, token, stage, (room, id) -> room.finish(id, now()));
    }

    public void restart(String code, String token, String stage) {
        actAt(code, token, stage, (room, id) -> room.backToLobby(id, now()));
    }

    public void changeImage(String code, String token, String stage) {
        Room room = room(code);
        synchronized (room) {
            String id = player(room, token).id();
            if (!room.stage().equals(stage)) {
                return;
            }
            room.checkCanChangeImage(id);
        }
        RoundImage image = images.next();
        actAt(code, token, stage, (r, id) -> r.changeImage(id, image, now()));
    }

    public void answer(String code, String token, String stage, String text) {
        if (!actAt(code, token, stage, (room, id) -> room.answer(id, text, now()))) {
            throw new GameException("Trop tard, le temps d'écriture est terminé.");
        }
    }

    public void vote(String code, String token, String stage, String answerId) {
        actAt(code, token, stage, (room, id) -> room.vote(id, answerId, now()));
    }

    public void skip(String code, String token, String stage) {
        actAt(code, token, stage, (room, id) -> room.skip(id, now()));
    }

    public void distribute(String code, String token, Map<String, Integer> sipsByPlayer) {
        act(code, token, (room, id) -> room.distribute(id, sipsByPlayer, now()));
    }

    @Scheduled(fixedDelay = 500)
    void tick() {
        for (Room room : rooms.values()) {
            try {
                synchronized (room) {
                    if (room.players().isEmpty() || room.inactiveSince(now(), ROOM_TTL_MS)) {
                        rooms.remove(room.code());
                    } else if (room.tick(now())) {
                        broadcast(room);
                    }
                }
            } catch (RuntimeException e) {
                log.error("Erreur sur le salon {}", room.code(), e);
            }
        }
    }

    private void act(String code, String token, RoomAction action) {
        Room room = room(code);
        synchronized (room) {
            action.apply(room, player(room, token).id());
            broadcast(room);
        }
    }

    /**
     * N'agit que si la partie en est toujours à l'étape que le joueur avait sous les yeux.
     * Vérification et action se font sous le même verrou : deux votes simultanés ne se gênent pas.
     *
     * @return faux si la partie avait déjà avancé (double appui, dernier vote, chrono écoulé)
     */
    private boolean actAt(String code, String token, String stage, RoomAction action) {
        Room room = room(code);
        synchronized (room) {
            String playerId = player(room, token).id();
            if (!room.stage().equals(stage)) {
                return false;
            }
            action.apply(room, playerId);
            broadcast(room);
            return true;
        }
    }

    private void broadcast(Room room) {
        long now = now();
        for (Player player : room.players()) {
            notifier.send(player.token(), RoomView.of(room, player, now));
        }
    }

    private Room room(String code) {
        Room room = rooms.get(normalize(code));
        if (room == null) {
            throw new RoomNotFoundException();
        }
        return room;
    }

    private static Player player(Room room, String token) {
        return room.findByToken(token).orElseThrow(NotInRoomException::new);
    }

    private static String normalize(String code) {
        return code.strip().toUpperCase(Locale.ROOT);
    }

    private String newCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
        }
        return code.toString();
    }

    private static long now() {
        return System.nanoTime() / 1_000_000;
    }

    @FunctionalInterface
    private interface RoomAction {
        void apply(Room room, String playerId);
    }
}
