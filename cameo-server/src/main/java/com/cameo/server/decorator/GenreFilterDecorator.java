package com.cameo.server.decorator;

import com.cameo.common.model.Movie;

public class GenreFilterDecorator extends MovieFilterDecorator {
    private final String genre;

    public GenreFilterDecorator(MovieFilter inner, String genre) {
        super(inner);
        this.genre = genre;
    }

    @Override
    protected boolean accepts(Movie movie) {
        return movie.genres().stream().anyMatch(g -> g.equalsIgnoreCase(genre));
    }
}
