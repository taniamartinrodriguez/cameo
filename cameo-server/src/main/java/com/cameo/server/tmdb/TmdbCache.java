package com.cameo.server.tmdb;

import com.cameo.common.model.Actor;
import com.cameo.common.model.Movie;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/** Proxy/decorador con caché en memoria y TTL sobre otro {@link MovieRepository}. */
public class TmdbCache implements MovieRepository {
    public static final Duration DEFAULT_TTL = Duration.ofMinutes(30);

    private record Entry<V>(V value, Instant expiresAt) { }

    private final MovieRepository delegate;
    private final Duration ttl;
    private final Clock clock;

    private final Map<Long, Entry<Movie>> movies = new ConcurrentHashMap<>();
    private final Map<Integer, Entry<List<Movie>>> popular = new ConcurrentHashMap<>();
    private final Map<Long, Entry<List<Actor>>> casts = new ConcurrentHashMap<>();

    public TmdbCache(MovieRepository delegate) {
        this(delegate, DEFAULT_TTL, Clock.systemUTC());
    }

    public TmdbCache(MovieRepository delegate, Duration ttl, Clock clock) {
        this.delegate = delegate;
        this.ttl = ttl;
        this.clock = clock;
    }

    @Override
    public List<Movie> fetchPopularMovies(int page) {
        return cached(popular, page, () -> List.copyOf(delegate.fetchPopularMovies(page)));
    }

    @Override
    public Optional<Movie> fetchMovieById(long id) {
        Entry<Movie> hit = movies.get(id);
        if (hit != null && !expired(hit)) {
            return Optional.of(hit.value());
        }
        // Un Optional vacío no se cachea.
        Optional<Movie> loaded = delegate.fetchMovieById(id);
        if (loaded.isPresent()) {
            movies.put(id, new Entry<>(loaded.get(), now().plus(ttl)));
        } else {
            movies.remove(id);
        }
        return loaded;
    }

    @Override
    public List<Actor> fetchMovieCast(long movieId) {
        return cached(casts, movieId, () -> List.copyOf(delegate.fetchMovieCast(movieId)));
    }

    /** Las búsquedas no se cachean. */
    @Override
    public List<Movie> searchMovies(String query) {
        return delegate.searchMovies(query);
    }

    public void clear() {
        movies.clear();
        popular.clear();
        casts.clear();
    }

    private <K, V> V cached(Map<K, Entry<V>> map, K key, Supplier<V> loader) {
        return map.compute(key, (k, existing) ->
                existing != null && !expired(existing)
                        ? existing
                        : new Entry<>(loader.get(), now().plus(ttl))).value();
    }

    private boolean expired(Entry<?> e) {
        return !now().isBefore(e.expiresAt());
    }

    private Instant now() {
        return clock.instant();
    }
}
