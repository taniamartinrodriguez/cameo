package com.cameo.server.decorator;

import com.cameo.common.model.Movie;
import java.util.List;

/** Decorador base: aplica el filtro envuelto y luego su propio criterio. */
public abstract class MovieFilterDecorator implements MovieFilter {
    private final MovieFilter inner;

    protected MovieFilterDecorator(MovieFilter inner) {
        this.inner = java.util.Objects.requireNonNull(inner);
    }

    @Override
    public List<Movie> apply(List<Movie> movies) {
        return inner.apply(movies).stream().filter(this::accepts).toList();
    }

    protected abstract boolean accepts(Movie movie);
}
