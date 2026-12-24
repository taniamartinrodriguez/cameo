package com.cameo.server.factory;

import com.cameo.common.model.Actor;
import com.cameo.common.model.Movie;
import java.util.List;

/** Reto "actor intruso": 3 actores reales de {@code movie} y 1 que no actúa en ella. */
public record IntruderChallenge(Movie movie, List<Actor> options, Actor intruder) {
    public IntruderChallenge {
        options = List.copyOf(options);
        if (options.size() != 4 || !options.contains(intruder)) {
            throw new IllegalArgumentException("El reto necesita 4 opciones que incluyan al intruso");
        }
    }

    public boolean isIntruder(long actorId) {
        return intruder.id() == actorId;
    }
}
