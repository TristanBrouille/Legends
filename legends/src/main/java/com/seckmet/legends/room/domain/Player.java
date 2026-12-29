package com.seckmet.legends.room.domain;

public final class Player {

    static final int MAX_NAME_LENGTH = 16;

    private final String id;
    private final String token;
    private final String name;
    private int connections;
    private long disconnectedAt;
    private int wins;
    private int sipsGiven;
    private int sipsTaken;

    Player(String id, String token, String name, long now) {
        this.id = id;
        this.token = token;
        this.name = name;
        this.disconnectedAt = now;
    }

    static String cleanName(String rawName) {
        String name = rawName == null ? "" : rawName.strip().replaceAll("\\s+", " ");
        if (name.isEmpty()) {
            throw new GameException("Choisis un pseudo.");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new GameException("Ton pseudo est trop long (" + MAX_NAME_LENGTH + " caractères maximum).");
        }
        return name;
    }

    void connect() {
        connections++;
    }

    void disconnect(long now) {
        connections = Math.max(0, connections - 1);
        disconnectedAt = now;
    }

    boolean absentSince(long now, long delayMs) {
        return !connected() && now - disconnectedAt >= delayMs;
    }

    void win() {
        wins++;
    }

    void give(int sips) {
        sipsGiven += sips;
    }

    void take(int sips) {
        sipsTaken += sips;
    }

    void resetScore() {
        sipsTaken = 0;
        wins = 0;
        sipsGiven = 0;
    }

    public String id() {
        return id;
    }

    /** Secret du joueur : ne jamais l'exposer aux autres. */
    public String token() {
        return token;
    }

    public String name() {
        return name;
    }

    public boolean connected() {
        return connections > 0;
    }

    public int wins() {
        return wins;
    }

    /** Bides et distributions reçues, sans les défis. */
    public int sipsTaken() {
        return sipsTaken;
    }

    public int sipsGiven() {
        return sipsGiven;
    }
}
