package com.cameo.server.factory;

import com.cameo.common.model.Movie;
import java.util.List;

/** Producto abstracto: elige la película de una ronda a partir de un pool. */
public interface RoundGenerator {
    Movie nextMovie(List<Movie> pool);
}
