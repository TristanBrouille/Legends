package com.seckmet.legends.room.domain;

/** Combien un gagnant distribue. */
public final class SipRule {

    /** Le total grandit d'un cran par groupe de 4 joueurs : à 12, chacun reçoit autant qu'à 4. */
    private static final int PLAYERS_PER_STEP = 4;

    private SipRule() {
    }

    /**
     * Palier du gagnant (il monte à chaque victoire) multiplié par la taille du groupe.
     * En cas d'égalité, on divise par le nombre de gagnants, arrondi à l'entier supérieur.
     */
    public static int sipsFor(Level level, int wins, int winners, int players) {
        if (wins < 1 || winners < 1 || players < 1) {
            throw new IllegalArgumentException("Il faut au moins une victoire, un gagnant et un joueur");
        }
        return Math.ceilDiv(level.step(wins) * Math.ceilDiv(players, PLAYERS_PER_STEP), winners);
    }

    /** Maximum pour une même personne, relevé s'il ne permet pas de tout distribuer. */
    static int maxPerPlayer(Level level, int sips, int targets) {
        return Math.max(level.maxPerPlayer(), Math.ceilDiv(sips, Math.max(1, targets)));
    }
}
