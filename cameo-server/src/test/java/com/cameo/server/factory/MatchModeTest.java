package com.cameo.server.factory;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.model.Movie;
import com.cameo.server.decorator.MovieFilter;
import com.cameo.server.support.StubMovieRepository;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class MatchModeTest {
    private final Movie a = new Movie(1, "A", List.of("Acción"), 8.0, 0, "x", 2000);
    private final Movie b = new Movie(2, "B", List.of("Acción"), 6.0, 0, "x", 2001);
    private final Movie c = new Movie(3, "C", List.of("Drama"), 9.0, 0, "x", 2002);
    private final Movie d = new Movie(4, "D", List.of("Acción", "Drama"), 7.5, 100, "x", 2003);
    private final StubMovieRepository repo = new StubMovieRepository().withPopular(1, a, b, c, d);

    @Test
    void filterChainIsAppliedToRepositoryMovies() {
        MovieFilter f = MatchModeFactory.buildFilter("acción", 7.0, 120);
        MatchRoundGenerator gen = new MatchModeFactory(repo, f).createRoundGenerator();
        assertEquals(List.of(a, d), gen.candidates());
    }

    @Test
    void nullOrBlankCriteriaAreIgnored() {
        assertEquals(List.of(a, b, c, d), MatchModeFactory.buildFilter(null, null, null).apply(List.of(a, b, c, d)));
        assertEquals(List.of(a, b, c, d), MatchModeFactory.buildFilter("  ", null, null).apply(List.of(a, b, c, d)));
    }

    @Test
    void durationFilterDoesNotExcludeListingMoviesWithUnknownRuntime() {
        MatchRoundGenerator gen = new MatchModeFactory(repo, MatchModeFactory.buildFilter(null, null, 90))
                .createRoundGenerator();
        assertEquals(List.of(a, b, c), gen.candidates()); // d dura 100 > 90
    }

    @Test
    void nextMovieIsOneOfTheCandidates() {
        MatchRoundGenerator gen = new MatchModeFactory(repo, MatchModeFactory.buildFilter("Drama", null, null),
                new Random(3)).createRoundGenerator();
        for (int i = 0; i < 20; i++) assertTrue(List.of(c, d).contains(gen.nextMovie()));
    }

    @Test
    void noCandidatesFailsClearly() {
        MatchRoundGenerator gen = new MatchModeFactory(repo, MatchModeFactory.buildFilter("Terror", null, null))
                .createRoundGenerator();
        assertTrue(gen.candidates().isEmpty());
        assertThrows(IllegalStateException.class, gen::nextMovie);
    }

    @Test
    void matchModeHasNoScoreAndNoHint() {
        MatchModeFactory f = new MatchModeFactory(repo);
        assertEquals(0, f.createScoringRule().score(true));
        assertEquals("", f.createHintProvider().hintFor(a));
    }
}
