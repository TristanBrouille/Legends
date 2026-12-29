package com.seckmet.legends.room.application;

/** Envoie l'état du salon à un joueur, sur tous ses onglets ouverts. */
public interface RoomNotifier {

    void send(String playerToken, RoomView view);

    /** Coupe les connexions d'un joueur parti ou exclu. */
    void close(String playerToken);
}
