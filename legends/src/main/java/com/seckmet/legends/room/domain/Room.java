package com.seckmet.legends.room.domain;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;

/** Un salon et sa partie. Non thread-safe : l'appelant doit synchroniser sur l'instance. */
public final class Room {

    public static final int MIN_PLAYERS = 3;
    public static final int MAX_PLAYERS = 16;
    public static final int MAX_ANSWER_LENGTH = 160;
    /** Marge laissée aux téléphones pour envoyer un brouillon à la dernière seconde. */
    static final long GRACE_MS = 1_500;
    static final long HOST_ABSENCE_MS = 30_000;

    private final String code;
    private final RandomGenerator random;
    private final List<Challenge> challenges;
    private final Map<String, Player> players = new LinkedHashMap<>();
    private String hostId;
    private GameSettings settings = GameSettings.DEFAULT;
    private Phase phase = Phase.LOBBY;
    private int round;
    private RoundImage image;
    private Long deadline;
    private long lastActivity;
    private long version;

    private final Map<String, Answer> answersByAuthor = new LinkedHashMap<>();
    private List<Answer> ballot = List.of();
    private final Map<String, String> votes = new HashMap<>();
    private final Map<String, Award> awards = new LinkedHashMap<>();

    /** Bides de la manche : chacun prend sa pénalité, quel que soit le nombre de joueurs. */
    private List<Gift> flops = List.of();
    /** Arrivés en cours de manche : pas de bide pour eux. */
    private final Set<String> lateArrivals = new HashSet<>();
    private final List<ActiveChallenge> activeChallenges = new ArrayList<>();

    /** Cartes restantes : aucune ne revient avant que toutes soient sorties. */
    private final Queue<Challenge> deck = new ArrayDeque<>();
    /** Joueurs qui n'ont pas encore eu la roue, pour que chacun y passe avant un deuxième tour. */
    private final List<String> awaitingWheel = new ArrayList<>();
    private String lastSpinnerId;
    private WheelTurn wheel;

    public Room(String code, RandomGenerator random, List<Challenge> challenges, long now) {
        this.code = code;
        this.random = random;
        this.challenges = List.copyOf(challenges);
        this.lastActivity = now;
    }

    // --- Joueurs ---

    public Player join(String rawName, long now) {
        String name = Player.cleanName(rawName);
        if (players.size() >= MAX_PLAYERS) {
            throw new GameException("Le salon est complet (" + MAX_PLAYERS + " joueurs).");
        }
        if (players.values().stream().anyMatch(p -> p.name().equalsIgnoreCase(name))) {
            throw new GameException("Ce pseudo est déjà pris dans le salon.");
        }
        Player player = new Player(newId(), UUID.randomUUID().toString(), name, now);
        players.put(player.id(), player);
        if (phase == Phase.WRITING || phase == Phase.VOTING) {
            lateArrivals.add(player.id());
        }
        if (hostId == null) {
            hostId = player.id();
        }
        touch(now);
        return player;
    }

    public void connect(String playerId, long now) {
        player(playerId).connect();
        touch(now);
    }

    public void disconnect(String playerId, long now) {
        Player player = players.get(playerId);
        if (player != null) {
            player.disconnect(now);
            touch(now);
        }
    }

    public void leave(String playerId, long now) {
        if (players.remove(playerId) == null) {
            return;
        }
        if (playerId.equals(hostId)) {
            hostId = players.values().stream().filter(Player::connected).findFirst()
                    .or(() -> players.values().stream().findFirst())
                    .map(Player::id).orElse(null);
        }
        votes.remove(playerId);
        awards.remove(playerId);
        activeChallenges.removeIf(c -> c.playerId().equals(playerId));
        if (phase == Phase.WRITING || phase == Phase.VOTING) {
            Answer removed = answersByAuthor.remove(playerId);
            if (removed != null) {
                ballot = ballot.stream().filter(a -> !a.equals(removed)).toList();
                votes.values().removeIf(removed.id()::equals);
            }
        }
        if (phase == Phase.WHEEL && wheel.challenge() == null && wheel.spinnerId().equals(playerId)
                && !players.isEmpty()) {
            wheel = newWheelTurn();
        }
        touch(now);
        advanceIfEveryoneIsDone(now);
    }

    public void kick(String requesterId, String targetId, long now) {
        requireHost(requesterId);
        if (requesterId.equals(targetId)) {
            throw new GameException("Tu ne peux pas t'exclure toi-même.");
        }
        leave(targetId, now);
    }

    // --- Déroulement ---

    public void changeSettings(String playerId, GameSettings newSettings, long now) {
        requireHost(playerId);
        requirePhase(Phase.LOBBY);
        settings = newSettings;
        touch(now);
    }

    /** Vérifie qu'une nouvelle manche peut commencer, avant d'aller chercher une image. */
    public void checkCanStartRound(String playerId) {
        requireHost(playerId);
        if (phase == Phase.LOBBY) {
            if (players.size() < MIN_PLAYERS) {
                throw new GameException("Il faut au moins " + MIN_PLAYERS + " joueurs pour commencer.");
            }
        } else {
            requirePhase(Phase.WHEEL);
        }
    }

    public void startRound(String playerId, RoundImage newImage, long now) {
        checkCanStartRound(playerId);
        if (phase == Phase.LOBBY) {
            round = 0;
            awaitingWheel.clear();
            lastSpinnerId = null;
            activeChallenges.clear();
            players.values().forEach(Player::resetScore);
        }
        if (phase != Phase.LOBBY) {
            activeChallenges.replaceAll(ActiveChallenge::afterOneRound);
            activeChallenges.removeIf(c -> c.roundsLeft() <= 0);
        }
        clearRound();
        round++;
        image = newImage;
        phase = Phase.WRITING;
        startTimer(settings.writingSeconds(), now);
        touch(now);
    }

    /** Après les résultats, une personne tirée au hasard reçoit la roue des défis. */
    public void openWheel(String playerId, long now) {
        requireHost(playerId);
        requirePhase(Phase.RESULTS);
        wheel = newWheelTurn();
        phase = Phase.WHEEL;
        touch(now);
    }

    public void spin(String playerId, long now) {
        requirePhase(Phase.WHEEL);
        if (!wheel.spinnerId().equals(playerId)) {
            throw new GameException("C'est à " + wheel.spinnerName() + " de lancer la roue.");
        }
        if (wheel.challenge() != null) {
            throw new GameException("La roue a déjà été lancée.");
        }
        wheel = new WheelTurn(wheel.spinnerId(), wheel.spinnerName(), drawChallenge(), null);
        if (wheel.challenge().kind() != Challenge.Kind.GIVE) {
            activate(player(playerId));
        }
        touch(now);
    }

    public void giveChallenge(String playerId, String targetId, long now) {
        requirePhase(Phase.WHEEL);
        if (!wheel.spinnerId().equals(playerId) || wheel.challenge() == null
                || wheel.challenge().kind() != Challenge.Kind.GIVE) {
            throw new GameException("Tu n'as pas de défi à donner.");
        }
        if (wheel.targetName() != null) {
            throw new GameException("Le défi est déjà donné.");
        }
        if (playerId.equals(targetId)) {
            throw new GameException("Ce défi, c'est pour quelqu'un d'autre.");
        }
        wheel = new WheelTurn(wheel.spinnerId(), wheel.spinnerName(), wheel.challenge(), player(targetId).name());
        activate(player(targetId));
        touch(now);
    }

    /** Un défi de 3 manches couvre les 3 manches suivantes, d'où le +1 décompté au lancement de la prochaine. */
    private void activate(Player player) {
        Challenge challenge = wheel.challenge();
        if (challenge.rounds() > 0) {
            int left = challenge.rounds() == Challenge.WHOLE_GAME ? Challenge.WHOLE_GAME : challenge.rounds() + 1;
            activeChallenges.add(
                    new ActiveChallenge(player.id(), player.name(), challenge.kind(), challenge.text(), left));
        }
    }

    private WheelTurn newWheelTurn() {
        List<Player> candidates = players.values().stream().filter(Player::connected).toList();
        if (candidates.isEmpty()) {
            candidates = players();
        }
        List<Player> waiting = waitingAmong(candidates);
        if (waiting.isEmpty()) {
            awaitingWheel.clear();
            awaitingWheel.addAll(players.keySet());
            if (candidates.size() > 1) {
                awaitingWheel.remove(lastSpinnerId);
            }
            waiting = waitingAmong(candidates);
        }
        Player spinner = waiting.get(random.nextInt(waiting.size()));
        awaitingWheel.remove(spinner.id());
        lastSpinnerId = spinner.id();
        return new WheelTurn(spinner.id(), spinner.name(), null, null);
    }

    private List<Player> waitingAmong(List<Player> candidates) {
        return candidates.stream().filter(p -> awaitingWheel.contains(p.id())).toList();
    }

    private Challenge drawChallenge() {
        if (deck.isEmpty()) {
            List<Challenge> shuffled = new ArrayList<>(challenges);
            Collections.shuffle(shuffled, random);
            deck.addAll(shuffled);
        }
        return deck.remove().at(settings.level());
    }

    public void finish(String playerId, long now) {
        requireHost(playerId);
        if (phase != Phase.WHEEL) {
            requirePhase(Phase.RESULTS);
        }
        phase = Phase.FINISHED;
        touch(now);
    }

    public void backToLobby(String playerId, long now) {
        requireHost(playerId);
        requirePhase(Phase.FINISHED);
        clearRound();
        activeChallenges.clear();
        round = 0;
        image = null;
        phase = Phase.LOBBY;
        players.values().forEach(Player::resetScore);
        touch(now);
    }

    public void checkCanChangeImage(String playerId) {
        requireHost(playerId);
        requirePhase(Phase.WRITING);
        if (!answersByAuthor.isEmpty()) {
            throw new GameException("Trop tard, quelqu'un a déjà répondu sur cette image.");
        }
    }

    public void changeImage(String playerId, RoundImage newImage, long now) {
        checkCanChangeImage(playerId);
        image = newImage;
        startTimer(settings.writingSeconds(), now);
        touch(now);
    }

    public void answer(String playerId, String rawText, long now) {
        requirePhase(Phase.WRITING);
        Player author = player(playerId);
        String text = rawText == null ? "" : rawText.strip();
        if (text.isEmpty()) {
            throw new GameException("Écris quelque chose avant d'envoyer.");
        }
        if (text.length() > MAX_ANSWER_LENGTH) {
            throw new GameException("C'est trop long (" + MAX_ANSWER_LENGTH + " caractères maximum).");
        }
        answersByAuthor.put(playerId, new Answer(newId(), playerId, author.name(), text));
        touch(now);
        advanceIfEveryoneIsDone(now);
    }

    public void vote(String playerId, String answerId, long now) {
        requirePhase(Phase.VOTING);
        player(playerId);
        Answer choice = ballot.stream().filter(a -> a.id().equals(answerId)).findFirst()
                .orElseThrow(() -> new GameException("Cette réponse n'existe plus."));
        if (choice.authorId().equals(playerId)) {
            throw new GameException("Tu ne peux pas voter pour toi.");
        }
        votes.put(playerId, answerId);
        touch(now);
        advanceIfEveryoneIsDone(now);
    }

    /** L'hôte force la fin de l'écriture ou du vote. */
    public void skip(String playerId, long now) {
        requireHost(playerId);
        switch (phase) {
            case WRITING -> openVote(now);
            case VOTING -> closeVote(now);
            default -> throw new GameException("Il n'y a rien à passer pour l'instant.");
        }
        touch(now);
    }

    public void distribute(String playerId, Map<String, Integer> sipsByPlayer, long now) {
        requirePhase(Phase.RESULTS);
        Award award = awards.get(playerId);
        if (award == null) {
            throw new GameException("Seul un gagnant distribue des gorgées.");
        }
        if (award.distributed()) {
            throw new GameException("Tu as déjà distribué tes gorgées.");
        }
        List<Gift> gifts = new ArrayList<>();
        long total = 0;
        for (Map.Entry<String, Integer> entry : sipsByPlayer.entrySet()) {
            Integer sips = entry.getValue();
            if (sips == null || sips < 0) {
                throw new GameException("Distribution invalide.");
            }
            if (sips == 0) {
                continue;
            }
            if (sips > award.maxPerPlayer()) {
                throw new GameException("Pas plus de " + award.maxPerPlayer() + " pour la même personne.");
            }
            if (entry.getKey().equals(playerId)) {
                throw new GameException("Les gorgées, c'est pour les autres.");
            }
            gifts.add(new Gift(player(entry.getKey()).name(), sips));
            total += sips;
        }
        if (total != award.sips()) {
            throw new GameException("Tu dois en distribuer exactement " + award.sips() + ".");
        }
        sipsByPlayer.forEach((targetId, sips) -> player(targetId).take(sips));
        awards.put(playerId, new Award(award.winnerId(), award.winnerName(), award.sips(), award.maxPerPlayer(),
                List.copyOf(gifts)));
        player(playerId).give(award.sips());
        touch(now);
    }

    /** À appeler régulièrement. Renvoie vrai si l'état du salon a changé. */
    public boolean tick(long now) {
        long before = version;
        if (deadline != null && now >= deadline + GRACE_MS) {
            if (phase == Phase.WRITING) {
                openVote(now);
            } else {
                closeVote(now);
            }
            version++;
        }
        Player host = players.get(hostId);
        if (host != null && host.absentSince(now, HOST_ABSENCE_MS)) {
            players.values().stream().filter(Player::connected).findFirst().ifPresent(next -> {
                hostId = next.id();
                version++;
            });
        }
        return version != before;
    }

    private void advanceIfEveryoneIsDone(long now) {
        if (players.isEmpty()) {
            return;
        }
        if (phase == Phase.WRITING && players.keySet().stream().allMatch(answersByAuthor::containsKey)) {
            openVote(now);
        } else if (phase == Phase.VOTING && players.keySet().stream().allMatch(this::hasVotedOrCannot)) {
            closeVote(now);
        }
    }

    private boolean hasVotedOrCannot(String playerId) {
        return votes.containsKey(playerId) || ballot.stream().allMatch(a -> a.authorId().equals(playerId));
    }

    private void openVote(long now) {
        List<Answer> shuffled = new ArrayList<>(answersByAuthor.values());
        Collections.shuffle(shuffled, random);
        ballot = List.copyOf(shuffled);
        phase = Phase.VOTING;
        if (ballot.size() < 2) {
            // Une seule réponse : elle gagne d'office. Aucune : manche blanche.
            endRound(ballot);
        } else {
            startTimer(settings.votingSeconds(), now);
        }
    }

    private void closeVote(long now) {
        int best = ballot.stream().mapToInt(a -> votesFor(a.id())).max().orElse(0);
        endRound(best == 0 ? List.of() : ballot.stream().filter(a -> votesFor(a.id()) == best).toList());
    }

    private void endRound(List<Answer> winningAnswers) {
        for (Answer answer : winningAnswers) {
            Player winner = player(answer.authorId());
            winner.win();
            int sips = SipRule.sipsFor(settings.level(), winner.wins(), winningAnswers.size(), players.size());
            int maxPerPlayer = SipRule.maxPerPlayer(settings.level(), sips, players.size() - 1);
            awards.put(winner.id(), new Award(winner.id(), winner.name(), sips, maxPerPlayer, List.of()));
        }
        List<Player> flopped = players.values().stream().filter(this::hasFlopped).toList();
        flopped.forEach(p -> p.take(settings.level().flopSips()));
        flops = flopped.stream().map(p -> new Gift(p.name(), settings.level().flopSips())).toList();
        phase = Phase.RESULTS;
        deadline = null;
    }

    /** Aucun vote reçu, ou aucune légende envoyée. */
    private boolean hasFlopped(Player player) {
        if (awards.containsKey(player.id()) || lateArrivals.contains(player.id())) {
            return false;
        }
        Answer answer = answersByAuthor.get(player.id());
        return answer == null || votesFor(answer.id()) == 0;
    }

    private void clearRound() {
        flops = List.of();
        lateArrivals.clear();
        answersByAuthor.clear();
        ballot = List.of();
        votes.clear();
        awards.clear();
        wheel = null;
        deadline = null;
    }

    private void startTimer(int seconds, long now) {
        deadline = now + seconds * 1_000L;
    }

    private void touch(long now) {
        lastActivity = now;
        version++;
    }

    private Player player(String playerId) {
        Player player = players.get(playerId);
        if (player == null) {
            throw new GameException("Ce joueur n'est plus dans le salon.");
        }
        return player;
    }

    private void requireHost(String playerId) {
        if (!playerId.equals(hostId)) {
            throw new GameException("Seul l'hôte du salon peut faire ça.");
        }
    }

    private void requirePhase(Phase expected) {
        if (phase != expected) {
            throw new GameException("Trop tard, la partie est déjà passée à la suite.");
        }
    }

    private static String newId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    // --- Lecture ---

    public Optional<Player> findByToken(String token) {
        return players.values().stream().filter(p -> p.token().equals(token)).findFirst();
    }

    public boolean isDone(String playerId) {
        return switch (phase) {
            case WRITING -> answersByAuthor.containsKey(playerId);
            case VOTING -> hasVotedOrCannot(playerId);
            default -> false;
        };
    }

    public int votesFor(String answerId) {
        return (int) votes.values().stream().filter(answerId::equals).count();
    }

    public Optional<Answer> answerOf(String playerId) {
        return Optional.ofNullable(answersByAuthor.get(playerId));
    }

    public Optional<String> voteOf(String playerId) {
        return Optional.ofNullable(votes.get(playerId));
    }

    public Optional<Long> remainingMs(long now) {
        return Optional.ofNullable(deadline).map(d -> Math.max(0, d - now));
    }

    public boolean inactiveSince(long now, long delayMs) {
        return players.values().stream().noneMatch(Player::connected) && now - lastActivity >= delayMs;
    }

    public String code() {
        return code;
    }

    public List<Player> players() {
        return List.copyOf(players.values());
    }

    public String hostId() {
        return hostId;
    }

    public GameSettings settings() {
        return settings;
    }

    public Phase phase() {
        return phase;
    }

    /** Moment précis de la partie, par exemple « VOTING-3 ». Sert à reconnaître une action arrivée après coup. */
    public String stage() {
        return phase + "-" + round;
    }

    public int round() {
        return round;
    }

    public RoundImage image() {
        return image;
    }

    public List<Answer> ballot() {
        return ballot;
    }

    public List<Award> awards() {
        return List.copyOf(awards.values());
    }

    public List<Gift> flops() {
        return flops;
    }

    public List<ActiveChallenge> activeChallenges() {
        return List.copyOf(activeChallenges);
    }

    /** Null hors de la phase WHEEL et de l'écran final. */
    public WheelTurn wheel() {
        return wheel;
    }

    public long version() {
        return version;
    }
}
