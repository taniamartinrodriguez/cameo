package com.cameo.server.tmdb;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.model.Actor;
import com.cameo.common.model.Movie;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TmdbCacheTest {
    static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void advance(Duration d) { now = now.plus(d); }
    }

    static class CountingRepo implements MovieRepository {
        final AtomicInteger byId = new AtomicInteger(), popular = new AtomicInteger(),
                cast = new AtomicInteger(), search = new AtomicInteger();
        boolean missing = false;
        final Movie movie = new Movie(1, "Matrix", List.of("Acción"), 8.2, 136, "...");

        @Override public List<Movie> fetchPopularMovies(int page) { popular.incrementAndGet(); return List.of(movie); }
        @Override public Optional<Movie> fetchMovieById(long id) {
            byId.incrementAndGet();
            return missing ? Optional.empty() : Optional.of(movie);
        }
        @Override public List<Actor> fetchMovieCast(long movieId) { cast.incrementAndGet(); return List.of(new Actor(9, "Neo")); }
        @Override public List<Movie> searchMovies(String q) { search.incrementAndGet(); return List.of(movie); }
    }

    private CountingRepo repo;
    private MutableClock clock;
    private TmdbCache cache;

    @BeforeEach
    void setUp() {
        repo = new CountingRepo();
        clock = new MutableClock();
        cache = new TmdbCache(repo, Duration.ofMinutes(30), clock);
    }

    @Test
    void secondFetchByIdHitsCache() {
        assertEquals(cache.fetchMovieById(1), cache.fetchMovieById(1));
        assertEquals(1, repo.byId.get());
    }

    @Test
    void popularCachedPerPage() {
        cache.fetchPopularMovies(1);
        cache.fetchPopularMovies(1);
        assertEquals(1, repo.popular.get());
        cache.fetchPopularMovies(2);
        assertEquals(2, repo.popular.get());
    }

    @Test
    void castCachedPerMovie() {
        cache.fetchMovieCast(1);
        cache.fetchMovieCast(1);
        assertEquals(1, repo.cast.get());
        cache.fetchMovieCast(2);
        assertEquals(2, repo.cast.get());
    }

    @Test
    void clearInvalidatesEverything() {
        cache.fetchMovieById(1);
        cache.fetchPopularMovies(1);
        cache.fetchMovieCast(1);
        cache.clear();
        cache.fetchMovieById(1);
        cache.fetchPopularMovies(1);
        cache.fetchMovieCast(1);
        assertEquals(2, repo.byId.get());
        assertEquals(2, repo.popular.get());
        assertEquals(2, repo.cast.get());
    }

    @Test
    void entriesExpireAfterTtl() {
        cache.fetchMovieById(1);
        clock.advance(Duration.ofMinutes(29));
        cache.fetchMovieById(1);
        assertEquals(1, repo.byId.get());

        clock.advance(Duration.ofMinutes(1)); // justo en el TTL: caducado
        cache.fetchMovieById(1);
        assertEquals(2, repo.byId.get());
    }

    @Test
    void popularAndCastAlsoExpire() {
        cache.fetchPopularMovies(1);
        cache.fetchMovieCast(1);
        clock.advance(Duration.ofMinutes(31));
        cache.fetchPopularMovies(1);
        cache.fetchMovieCast(1);
        assertEquals(2, repo.popular.get());
        assertEquals(2, repo.cast.get());
    }

    @Test
    void emptyResultIsNotCached() {
        repo.missing = true;
        assertTrue(cache.fetchMovieById(1).isEmpty());
        assertTrue(cache.fetchMovieById(1).isEmpty());
        assertEquals(2, repo.byId.get());
    }

    @Test
    void searchIsNotCached() {
        cache.searchMovies("matrix");
        cache.searchMovies("matrix");
        assertEquals(2, repo.search.get());
    }

    @Test
    void cachedListsAreImmutable() {
        assertThrows(UnsupportedOperationException.class,
                () -> cache.fetchPopularMovies(1).add(repo.movie));
    }

    @Test
    void concurrentCallsLoadOnlyOnce() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<List<Movie>>> fs = new java.util.ArrayList<>();
        for (int i = 0; i < 32; i++) fs.add(pool.submit(() -> cache.fetchPopularMovies(1)));
        for (Future<List<Movie>> f : fs) assertEquals(1, f.get().size());
        pool.shutdown();
        assertEquals(1, repo.popular.get());
    }
}
