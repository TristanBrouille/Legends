package com.seckmet.legends.room.domain;

/** Action refusée par les règles du jeu. Le message est affiché tel quel au joueur. */
public class GameException extends RuntimeException {

    public GameException(String message) {
        super(message);
    }
}
