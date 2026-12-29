package com.seckmet.legends.room.domain;

public record GameSettings(Level level, int rounds, int writingSeconds, int votingSeconds) {

    public static final GameSettings DEFAULT = new GameSettings(Level.CHILL, 10, 60, 45);

    public GameSettings {
        if (level == null) {
            throw new GameException("Choisis un niveau.");
        }
        requireBetween(rounds, 1, 30, "Le nombre de manches");
        requireBetween(writingSeconds, 15, 300, "Le temps d'écriture");
        requireBetween(votingSeconds, 15, 300, "Le temps de vote");
    }

    private static void requireBetween(int value, int min, int max, String label) {
        if (value < min || value > max) {
            throw new GameException(label + " doit être entre " + min + " et " + max + ".");
        }
    }
}
