package com.seckmet.legends.room.domain;

/** Intensité de la partie. Tous les chiffres qui règlent « combien on boit » sont ici. */
public enum Level {
    /** Sans alcool : on distribue des points de honte, et la personne qui en a le plus fait un gage à la fin. */
    SOBER(0, 4, 1, 1, 3),
    CHILL(0, 4, 1, 1, 3),
    HARD(1, 6, 2, 2, 5);

    private static final int MAX_CARD_SIPS = 5;

    private final int startBonus;
    private final int maxStep;
    private final int flopSips;
    private final int cardFactor;
    private final int maxPerPlayer;

    Level(int startBonus, int maxStep, int flopSips, int cardFactor, int maxPerPlayer) {
        this.startBonus = startBonus;
        this.maxStep = maxStep;
        this.flopSips = flopSips;
        this.cardFactor = cardFactor;
        this.maxPerPlayer = maxPerPlayer;
    }

    /** Palier du gagnant : monte à chaque victoire, jusqu'au plafond. */
    int step(int wins) {
        return Math.min(wins + startBonus, maxStep);
    }

    /** Ce que coûte un bide : aucun vote, ou pas de légende envoyée. */
    public int flopSips() {
        return flopSips;
    }

    /** Plafond qu'un gagnant peut donner à une même personne, pour ne pas s'acharner sur quelqu'un. */
    int maxPerPlayer() {
        return maxPerPlayer;
    }

    /** Complète une carte : {1} devient « 1 gorgée », « 2 gorgées » ou « 1 point de honte ». */
    String fill(String template) {
        String text = template.replace("{unites}", this == SOBER ? "points de honte" : "gorgées");
        for (int count = 1; count <= MAX_CARD_SIPS; count++) {
            text = text.replace("{" + count + "}", label(Math.min(count * cardFactor, MAX_CARD_SIPS)));
        }
        return text;
    }

    private String label(int count) {
        String plural = count > 1 ? "s" : "";
        return count + "\u00a0" + (this == SOBER ? "point" + plural + " de honte" : "gorgée" + plural);
    }
}
