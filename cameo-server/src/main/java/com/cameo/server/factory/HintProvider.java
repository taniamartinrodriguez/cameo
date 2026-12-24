package com.cameo.server.factory;

import com.cameo.common.model.Movie;

/** Producto abstracto: pistas por niveles (1 = la menos reveladora). */
public interface HintProvider {
    int maxLevel();

    /** @throws IllegalArgumentException si el nivel no está en 1..maxLevel(). */
    String hintFor(Movie movie, int level);

    default String hintFor(Movie movie) {
        return hintFor(movie, 1);
    }
}
