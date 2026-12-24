package com.cameo.server.decorator;

import com.cameo.common.model.Movie;

public class MinRatingFilterDecorator extends MovieFilterDecorator {
    private final double minRating;

    public MinRatingFilterDecorator(MovieFilter inner, double minRating) {
        super(inner);
        this.minRating = minRating;
    }

    @Override
    protected boolean accepts(Movie movie) {
        return movie.rating() >= minRating;
    }
}
