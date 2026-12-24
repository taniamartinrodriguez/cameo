package com.cameo.server.factory;

import com.cameo.common.model.GameModeType;

/** Selecciona la fábrica concreta según el modo. */
public final class GameModeFactories {
    private GameModeFactories() { }

    public static GameModeFactory forMode(GameModeType mode) {
        return switch (mode) {
            case MATCH -> new MatchModeFactory();
            case CINEPHILE -> new CinephileModeFactory();
            case IMPOSTOR -> new ImpostorModeFactory();
        };
    }
}
