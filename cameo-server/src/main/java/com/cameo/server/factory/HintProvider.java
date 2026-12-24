package com.cameo.server.factory;

import com.cameo.common.model.Movie;

/** Producto abstracto: pista asociada a una película. */
public interface HintProvider {
    String hintFor(Movie movie);
}
