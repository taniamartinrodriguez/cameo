package com.cameo.server.decorator;

import com.cameo.common.model.Movie;
import java.util.List;

/** Componente del patrón Decorador: filtra una lista de películas. */
public interface MovieFilter {
    List<Movie> apply(List<Movie> movies);
}
