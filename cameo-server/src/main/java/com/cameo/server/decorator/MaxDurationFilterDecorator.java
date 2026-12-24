package com.cameo.server.decorator;

import com.cameo.common.model.Movie;

public class MaxDurationFilterDecorator extends MovieFilterDecorator {
    private final int maxMinutes;

    public MaxDurationFilterDecorator(MovieFilter inner, int maxMinutes) {
        super(inner);
        this.maxMinutes = maxMinutes;
    }

    @Override
    protected boolean accepts(Movie movie) {
        return movie.runtimeMinutes() <= maxMinutes;
    }
}
