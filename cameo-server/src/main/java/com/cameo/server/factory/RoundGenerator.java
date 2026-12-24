package com.cameo.server.factory;

import com.cameo.common.model.Movie;

/** Producto abstracto: elige la película de una ronda consultando su {@code MovieRepository}. */
public interface RoundGenerator {
    /** @throws IllegalStateException si no hay ninguna película elegible. */
    Movie nextMovie();
}
