package com.cameo.server.factory;

import com.cameo.common.model.Movie;
import com.cameo.server.tmdb.MovieRepository;
import java.util.List;
import java.util.Random;

/** Elige una película al azar de las primeras páginas de populares del repositorio. */
public class RandomPopularRoundGenerator implements RoundGenerator {
    static final int MAX_PAGE = 5;

    protected final MovieRepository repository;
    protected final Random random;

    public RandomPopularRoundGenerator(MovieRepository repository, Random random) {
        this.repository = repository;
        this.random = random;
    }

    /** Criterio de elegibilidad; las subclases pueden restringirlo. */
    protected boolean eligible(Movie movie) {
        return true;
    }

    protected List<Movie> pool(int page) {
        return repository.fetchPopularMovies(page).stream().filter(this::eligible).toList();
    }

    @Override
    public Movie nextMovie() {
        List<Movie> pool = pool(1 + random.nextInt(MAX_PAGE));
        if (pool.isEmpty()) {
            pool = pool(1);
        }
        if (pool.isEmpty()) {
            throw new IllegalStateException("No hay películas disponibles para la ronda");
        }
        return pool.get(random.nextInt(pool.size()));
    }
}
