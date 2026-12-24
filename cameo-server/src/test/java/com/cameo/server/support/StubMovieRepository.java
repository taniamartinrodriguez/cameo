package com.cameo.server.support;

import com.cameo.common.model.Actor;
import com.cameo.common.model.Movie;
import com.cameo.server.tmdb.MovieRepository;
import com.cameo.server.tmdb.TmdbApiException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Repositorio en memoria para tests (sin red). */
public class StubMovieRepository implements MovieRepository {
    private final Map<Integer, List<Movie>> popular = new ConcurrentHashMap<>();
    private final Map<Long, List<Actor>> casts = new ConcurrentHashMap<>();
    /** Si no es null, toda llamada lanza un {@link TmdbApiException}. */
    public volatile boolean failing;

    public StubMovieRepository withPopular(int page, Movie... movies) {
        popular.put(page, List.of(movies));
        return this;
    }

    public StubMovieRepository withCast(long movieId, Actor... actors) {
        casts.put(movieId, List.of(actors));
        return this;
    }

    private void check() {
        if (failing) throw new TmdbApiException("TMDB respondió con HTTP 500", 500);
    }

    @Override public List<Movie> fetchPopularMovies(int page) {
        check();
        return popular.getOrDefault(page, List.of());
    }

    @Override public Optional<Movie> fetchMovieById(long id) {
        check();
        return popular.values().stream().flatMap(List::stream).filter(m -> m.id() == id).findFirst();
    }

    @Override public List<Actor> fetchMovieCast(long movieId) {
        check();
        return casts.getOrDefault(movieId, List.of());
    }

    @Override public List<Movie> searchMovies(String query) {
        check();
        return popular.values().stream().flatMap(List::stream)
                .filter(m -> m.title().toLowerCase().contains(query.toLowerCase())).toList();
    }
}
