package com.cameo.server.factory;

import com.cameo.common.model.Movie;
import com.cameo.server.decorator.MovieFilter;
import com.cameo.server.tmdb.MovieRepository;
import java.util.List;
import java.util.Random;

/** CineMatch: películas del repositorio filtradas por la cadena de {@link MovieFilter}. */
public class MatchRoundGenerator implements RoundGenerator {
    private final MovieRepository repository;
    private final MovieFilter filter;
    private final Random random;

    public MatchRoundGenerator(MovieRepository repository, MovieFilter filter, Random random) {
        this.repository = repository;
        this.filter = filter;
        this.random = random;
    }

    /** Películas de la página dada que cumplen los filtros. */
    public List<Movie> candidates(int page) {
        return filter.apply(repository.fetchPopularMovies(page));
    }

    public List<Movie> candidates() {
        return candidates(1);
    }

    @Override
    public Movie nextMovie() {
        List<Movie> candidates = candidates();
        if (candidates.isEmpty()) {
            throw new IllegalStateException("Ninguna película cumple los filtros");
        }
        return candidates.get(random.nextInt(candidates.size()));
    }
}
