package com.seckmet.legends.room.application;

public class NotInRoomException extends RuntimeException {

    public NotInRoomException() {
        super("Tu n'es plus dans ce salon.");
    }
}
