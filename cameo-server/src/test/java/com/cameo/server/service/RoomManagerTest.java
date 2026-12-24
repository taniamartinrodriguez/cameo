package com.cameo.server.service;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Player;
import com.cameo.common.model.Room;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RoomManagerTest {
    private final RoomManager manager = new RoomManager();
    private final Player ana = new Player("1", "Ana");
    private final Player leo = new Player("2", "Leo");

    @Test
    void createdCodeHasFourAlphanumericCharacters() {
        String code = manager.createRoom(GameModeType.MATCH);
        assertTrue(code.matches("[A-Z0-9]{4}"), code);
        assertTrue(manager.exists(code));
    }

    @Test
    void manyRoomsHaveUniqueCodes() {
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 500; i++) {
            assertTrue(codes.add(manager.createRoom(GameModeType.CINEPHILE)));
        }
    }

    @Test
    void playersCanJoinAndLeave() {
        String code = manager.createRoom(GameModeType.IMPOSTOR);
        manager.joinRoom(code, ana);
        manager.joinRoom(code, leo);
        Room room = manager.getRoom(code);
        assertEquals(GameModeType.IMPOSTOR, room.mode());
        assertEquals(2, room.players().size());

        manager.leaveRoom(code, ana.id());
        assertEquals(java.util.List.of(leo), manager.getRoom(code).players());
    }

    @Test
    void roomIsRemovedWhenLastPlayerLeaves() {
        String code = manager.createRoom(GameModeType.MATCH);
        manager.joinRoom(code, ana);
        manager.leaveRoom(code, ana.id());
        assertFalse(manager.exists(code));
        assertThrows(RoomNotFoundException.class, () -> manager.getRoom(code));
    }

    @Test
    void unknownRoomThrowsControlledError() {
        assertThrows(RoomNotFoundException.class, () -> manager.joinRoom("ZZZZ", ana));
        assertThrows(RoomNotFoundException.class, () -> manager.leaveRoom("ZZZZ", "1"));
        assertThrows(RoomNotFoundException.class, () -> manager.getRoom(null));
    }

    @Test
    void duplicatePlayerIdIsRejected() {
        String code = manager.createRoom(GameModeType.MATCH);
        manager.joinRoom(code, ana);
        assertThrows(IllegalStateException.class, () -> manager.joinRoom(code, ana));
    }
}
