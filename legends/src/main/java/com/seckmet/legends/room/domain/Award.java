package com.seckmet.legends.room.domain;

import java.util.List;

/**
 * Gorgées gagnées sur une manche. {@code gifts} est vide tant que le gagnant n'a pas distribué.
 *
 * @param maxPerPlayer maximum que le gagnant peut donner à une même personne
 */
public record Award(String winnerId, String winnerName, int sips, int maxPerPlayer, List<Gift> gifts) {

    public boolean distributed() {
        return !gifts.isEmpty();
    }
}
