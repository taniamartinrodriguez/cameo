package com.cameo.common.model;

import java.util.List;

/** Vista inmutable de una sala (snapshot). */
public record Room(String code, GameModeType mode, List<Player> players) {
    public Room {
        players = players == null ? List.of() : List.copyOf(players);
    }
}
