package com.cameo.server.decorator;

import com.cameo.common.model.Movie;
import java.util.List;

/** Componente concreto: no filtra nada. */
public class BaseMovieFilter implements MovieFilter {
    @Override
    public List<Movie> apply(List<Movie> movies) {
        return List.copyOf(movies);
    }
}
