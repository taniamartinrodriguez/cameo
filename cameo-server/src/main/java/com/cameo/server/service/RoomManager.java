package com.cameo.server.service;

import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Player;
import com.cameo.common.model.Room;
import com.cameo.server.mediator.DefaultGameRoomMediator;
import com.cameo.server.mediator.GameRoomMediator;
import java.security.SecureRandom;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Gestiona el ciclo de vida de las salas: cada una tiene su propio mediador. */
public class RoomManager {
    static final int CODE_LENGTH = 4;
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private record RoomEntry(GameModeType mode, GameRoomMediator mediator) { }

    private final Map<String, RoomEntry> rooms = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    /** Crea una sala y devuelve su código único de 4 caracteres. */
    public String createRoom(GameModeType mode) {
        while (true) {
            String code = randomCode();
            RoomEntry entry = new RoomEntry(mode, new DefaultGameRoomMediator(code, mode));
            if (rooms.putIfAbsent(code, entry) == null) {
                return code;
            }
        }
    }

    public GameRoomMediator joinRoom(String code, Player player) {
        RoomEntry entry = require(code);
        entry.mediator().joinRoom(player);
        return entry.mediator();
    }

    /** Saca al jugador; si la sala queda vacía se elimina. */
    public void leaveRoom(String code, String playerId) {
        RoomEntry entry = require(code);
        entry.mediator().leaveRoom(playerId);
        if (entry.mediator().getPlayers().isEmpty()) {
            rooms.remove(code, entry);
        }
    }

    public Room getRoom(String code) {
        RoomEntry entry = require(code);
        return new Room(code, entry.mode(), entry.mediator().getPlayers());
    }

    public GameRoomMediator getMediator(String code) {
        return require(code).mediator();
    }

    public boolean exists(String code) {
        return rooms.containsKey(code);
    }

    private RoomEntry require(String code) {
        RoomEntry entry = code == null ? null : rooms.get(code);
        if (entry == null) {
            throw new RoomNotFoundException(code);
        }
        return entry;
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
