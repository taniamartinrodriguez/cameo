package com.cameo.server.decorator;

import com.cameo.common.model.Movie;
import java.util.Objects;

/** Decorador base: renderiza el texto envuelto y luego lo transforma. */
public abstract class HintTextDecorator implements HintText {
    private final HintText inner;

    protected HintTextDecorator(HintText inner) {
        this.inner = Objects.requireNonNull(inner);
    }

    @Override
    public String render(Movie movie) {
        return transform(inner.render(movie), movie);
    }

    protected abstract String transform(String text, Movie movie);
}
