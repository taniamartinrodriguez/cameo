package com.cameo.server.service;

public class RoomNotFoundException extends RuntimeException {
    public RoomNotFoundException(String code) {
        super("La sala no existe: " + code);
    }
}
