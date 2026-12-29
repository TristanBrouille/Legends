package com.seckmet.legends.room.application;

public class RoomNotFoundException extends RuntimeException {

    public RoomNotFoundException() {
        super("Ce salon n'existe pas ou plus.");
    }
}
