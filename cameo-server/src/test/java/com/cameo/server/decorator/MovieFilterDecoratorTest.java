package com.cameo.server.decorator;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cameo.common.model.Movie;
import java.util.List;
import org.junit.jupiter.api.Test;

class MovieFilterDecoratorTest {
    private final Movie a = new Movie(1, "A", List.of("Drama"), 8.0, 100, "");
    private final Movie b = new Movie(2, "B", List.of("Action", "Drama"), 7.0, 90, "");
    private final Movie c = new Movie(3, "C", List.of("Comedy"), 8.5, 150, "");
    private final Movie d = new Movie(4, "D", List.of("Action"), 9.0, 110, "");
    private final List<Movie> movies = List.of(a, b, c, d);

    @Test
    void baseFilterReturnsEverything() {
        assertEquals(movies, new BaseMovieFilter().apply(movies));
    }

    @Test
    void minRatingKeepsRatingAtOrAboveThreshold() {
        assertEquals(List.of(a, c, d),
                new MinRatingFilterDecorator(new BaseMovieFilter(), 7.5).apply(movies));
    }

    @Test
    void maxDurationKeepsRuntimeAtOrBelowLimit() {
        assertEquals(List.of(a, b, d),
                new MaxDurationFilterDecorator(new BaseMovieFilter(), 120).apply(movies));
    }

    @Test
    void genreFilterIsCaseInsensitive() {
        assertEquals(List.of(b, d),
                new GenreFilterDecorator(new BaseMovieFilter(), "action").apply(movies));
    }

    @Test
    void chainMinRatingAndMaxDuration() {
        MovieFilter f = new MaxDurationFilterDecorator(
                new MinRatingFilterDecorator(new BaseMovieFilter(), 7.5), 120);
        assertEquals(List.of(a, d), f.apply(movies));
    }

    @Test
    void orderOfDecoratorsDoesNotMatter() {
        MovieFilter f1 = new MaxDurationFilterDecorator(
                new MinRatingFilterDecorator(new BaseMovieFilter(), 7.5), 120);
        MovieFilter f2 = new MinRatingFilterDecorator(
                new MaxDurationFilterDecorator(new BaseMovieFilter(), 120), 7.5);
        assertEquals(f1.apply(movies), f2.apply(movies));
    }

    @Test
    void threeDecoratorsChain() {
        MovieFilter f = new GenreFilterDecorator(new MaxDurationFilterDecorator(
                new MinRatingFilterDecorator(new BaseMovieFilter(), 7.5), 120), "Action");
        assertEquals(List.of(d), f.apply(movies));
    }

    @Test
    void emptyListYieldsEmpty() {
        assertEquals(List.of(),
                new MinRatingFilterDecorator(new BaseMovieFilter(), 5).apply(List.of()));
    }
}
