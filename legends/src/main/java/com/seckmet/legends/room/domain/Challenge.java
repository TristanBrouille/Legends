package com.seckmet.legends.room.domain;

/** @param rounds durée en manches : 0 pour tout de suite, {@link #WHOLE_GAME} pour toute la partie */
public record Challenge(Kind kind, int rounds, String text) {

    public static final int WHOLE_GAME = 999;

    public enum Kind {
        /** Défi pour la personne qui lance la roue. */
        TAKE,
        /** Défi qu'elle donne à quelqu'un d'autre. */
        GIVE,
        LUCK,
        BAD_LUCK
    }

    Challenge at(Level level) {
        return new Challenge(kind, rounds, level.fill(text));
    }
}
