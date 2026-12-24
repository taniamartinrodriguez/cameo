package com.cameo.server.factory;

import com.cameo.common.model.GameModeType;
import com.cameo.server.tmdb.MovieRepository;

/** Selecciona la fábrica concreta según el modo. */
public final class GameModeFactories {
    private GameModeFactories() { }

    public static GameModeFactory forMode(GameModeType mode, MovieRepository repository) {
        return switch (mode) {
            case MATCH -> new MatchModeFactory(repository);
            case CINEPHILE -> new CinephileModeFactory(repository);
            case IMPOSTOR -> new ImpostorModeFactory(repository);
        };
    }
}
