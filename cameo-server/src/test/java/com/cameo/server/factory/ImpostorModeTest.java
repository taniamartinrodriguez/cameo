package com.cameo.server.factory;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.model.Movie;
import com.cameo.server.support.StubMovieRepository;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class ImpostorModeTest {
    private final HintProvider hints = new ImpostorModeFactory(new StubMovieRepository()).createHintProvider();

    private static Movie m(String title, List<String> genres, int year) {
        return new Movie(1, title, genres, 7, 100, "sinopsis", year);
    }

    @Test
    void hintNeverContainsTheTitle() {
        List<Movie> movies = List.of(
                m("Matrix", List.of("Acción"), 1999),
                m("Western", List.of("Western"), 1966),      // título = género
                m("Acción", List.of("Acción"), 1990),
                m("años 90", List.of("Drama"), 1994),        // título = fragmento de la década
                m("película", List.of("Drama"), 2001),       // título = parte del texto fijo
                m("Es", List.of("Drama"), 2001),
                m("2000", List.of("Drama"), 2005),
                m("ALIEN", List.of(), 0));
        for (Movie movie : movies) {
            String hint = hints.hintFor(movie, 1);
            assertFalse(hint.toLowerCase(Locale.ROOT).contains(movie.title().toLowerCase(Locale.ROOT)),
                    movie.title() + " -> " + hint);
        }
    }

    @Test
    void hintHasFirstGenreAndDecade() {
        assertEquals("Es una película de Acción de los años 90",
                hints.hintFor(m("Matrix", List.of("Acción", "Ciencia ficción"), 1999), 1));
        assertEquals("Es una película de Drama de los años 2000",
                hints.hintFor(m("X", List.of("Drama"), 2005), 1));
        assertEquals("Es una película de Drama de los años 2020",
                hints.hintFor(m("X", List.of("Drama"), 2024), 1));
    }

    @Test
    void fallsBackWhenGenreOrYearAreMissing() {
        assertEquals("Es una película de Drama", hints.hintFor(m("X", List.of("Drama"), 0), 1));
        assertEquals("Es una película de los años 80", hints.hintFor(m("X", List.of(), 1985), 1));
        assertEquals("Es una película", hints.hintFor(m("X", List.of(), 0), 1));
    }

    @Test
    void usesQuestionMarkWhenEverythingWouldLeakTheTitle() {
        assertEquals("¿?", hints.hintFor(m("a", List.of(), 0), 1));
    }

    @Test
    void onlyLevelOneExists() {
        assertEquals(1, hints.maxLevel());
        assertThrows(IllegalArgumentException.class, () -> hints.hintFor(m("X", List.of(), 0), 2));
    }

    @Test
    void scoringAndRoundsWork() {
        StubMovieRepository repo = new StubMovieRepository().withPopular(1, m("X", List.of("Drama"), 2001));
        GameModeFactory f = new ImpostorModeFactory(repo);
        assertEquals(5, f.createScoringRule().score(true));
        assertEquals(0, f.createScoringRule().score(false));
        assertEquals("X", f.createRoundGenerator().nextMovie().title());
    }
}
