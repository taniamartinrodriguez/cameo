package com.cameo.server.factory;

import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Movie;
import com.cameo.server.decorator.BaseMovieFilter;
import com.cameo.server.decorator.GenreFilterDecorator;
import com.cameo.server.decorator.MaxDurationFilterDecorator;
import com.cameo.server.decorator.MinRatingFilterDecorator;
import com.cameo.server.decorator.MovieFilter;
import com.cameo.server.tmdb.MovieRepository;
import java.util.Random;

/** CineMatch: sin puntuación ni pistas; las películas salen del repositorio con filtros. */
public class MatchModeFactory implements GameModeFactory {
    private final MovieRepository repository;
    private final MovieFilter filter;
    private final Random random;

    public MatchModeFactory(MovieRepository repository) {
        this(repository, new BaseMovieFilter(), new Random());
    }

    public MatchModeFactory(MovieRepository repository, MovieFilter filter) {
        this(repository, filter, new Random());
    }

    public MatchModeFactory(MovieRepository repository, MovieFilter filter, Random random) {
        this.repository = repository;
        this.filter = filter;
        this.random = random;
    }

    /** Construye la cadena Género → NotaMínima → DuraciónMáxima; los criterios nulos se omiten. */
    public static MovieFilter buildFilter(String genre, Double minRating, Integer maxDurationMinutes) {
        MovieFilter filter = new BaseMovieFilter();
        if (genre != null && !genre.isBlank()) {
            filter = new GenreFilterDecorator(filter, genre.strip());
        }
        if (minRating != null) {
            filter = new MinRatingFilterDecorator(filter, minRating);
        }
        if (maxDurationMinutes != null) {
            filter = new MaxDurationFilterDecorator(filter, maxDurationMinutes);
        }
        return filter;
    }

    @Override public GameModeType getMode() { return GameModeType.MATCH; }

    @Override public MatchRoundGenerator createRoundGenerator() {
        return new MatchRoundGenerator(repository, filter, random);
    }
    @Override public ScoringRule createScoringRule() { return new NoScoring(); }
    @Override public HintProvider createHintProvider() { return new NoHint(); }

    static class NoScoring implements ScoringRule {
        @Override public int score(boolean success, int hintsUsed) { return 0; }
    }

    static class NoHint implements HintProvider {
        @Override public int maxLevel() { return 1; }
        @Override public String hintFor(Movie movie, int level) {
            if (level != 1) throw new IllegalArgumentException("Nivel de pista inválido: " + level);
            return "";
        }
    }
}
