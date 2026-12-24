package com.cameo.server.tmdb;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.model.Actor;
import com.cameo.common.model.Movie;
import com.cameo.server.factory.CinephileModeFactory;
import com.cameo.server.factory.IntruderChallenge;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DemoMovieRepositoryTest {
    private final DemoMovieRepository repo = new DemoMovieRepository();

    @Test
    void pagesCoverAllMoviesWithoutDuplicates() {
        List<Movie> p1 = repo.fetchPopularMovies(1), p2 = repo.fetchPopularMovies(2);
        assertEquals(5, p1.size());
        assertEquals(5, p2.size());
        assertTrue(repo.fetchPopularMovies(3).isEmpty());
        assertTrue(repo.fetchPopularMovies(0).isEmpty());
        Set<Long> ids = new HashSet<>();
        p1.forEach(m -> assertTrue(ids.add(m.id())));
        p2.forEach(m -> assertTrue(ids.add(m.id())));
    }

    @Test
    void everyMovieHasCompleteDataAndCast() {
        for (Movie m : repo.fetchPopularMovies(1)) {
            assertFalse(m.overview().isBlank());
            assertTrue(m.releaseYear() > 1900);
            assertFalse(m.genres().isEmpty());
            assertTrue(repo.fetchMovieCast(m.id()).size() >= 4);
            assertEquals(m, repo.fetchMovieById(m.id()).orElseThrow());
        }
        assertTrue(repo.fetchMovieById(-1).isEmpty());
    }

    @Test
    void searchIgnoresCase() {
        assertEquals("Matrix", repo.searchMovies("MATR").get(0).title());
        assertTrue(repo.searchMovies("zzz").isEmpty());
    }

    @Test
    void intruderChallengeWorksWithDemoData() {
        for (long seed = 0; seed < 30; seed++) {
            IntruderChallenge c = new CinephileModeFactory(repo, new Random(seed))
                    .createRoundGenerator().generateIntruderChallenge();
            Set<Long> realIds = new HashSet<>();
            repo.fetchMovieCast(c.movie().id()).forEach(a -> realIds.add(a.id()));
            assertEquals(3, c.options().stream().filter(a -> realIds.contains(a.id())).count());
            assertFalse(realIds.contains(c.intruder().id()));
        }
    }
}
