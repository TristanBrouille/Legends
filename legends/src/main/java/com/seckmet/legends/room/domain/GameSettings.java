package com.seckmet.legends.room.domain;

public record GameSettings(Level level, int rounds) {

    public static final GameSettings DEFAULT = new GameSettings(Level.CHILL, 10);

    public GameSettings {
        if (level == null) {
            throw new GameException("Choisis un niveau.");
        }
        requireBetween(rounds, 1, 30, "Le nombre de manches");
    }

    private static void requireBetween(int value, int min, int max, String label) {
        if (value < min || value > max) {
            throw new GameException(label + " doit être entre " + min + " et " + max + ".");
        }
    }
}
