package com.seckmet.legends.room.domain;

/** Un défi en cours, rappelé à tout le monde. */
public record ActiveChallenge(String playerId, String playerName, Challenge.Kind kind, String text, int roundsLeft) {

    ActiveChallenge afterOneRound() {
        return roundsLeft == Challenge.WHOLE_GAME ? this
                : new ActiveChallenge(playerId, playerName, kind, text, roundsLeft - 1);
    }
}
