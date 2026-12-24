package com.cameo.server.factory;

import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Movie;

/** CineMatch: sin puntuación ni pistas; las películas se recorren en orden. */
public class MatchModeFactory implements GameModeFactory {
    @Override public GameModeType getMode() { return GameModeType.MATCH; }

    @Override public RoundGenerator createRoundGenerator() { return new SequentialRoundGenerator(); }
    @Override public ScoringRule createScoringRule() { return new NoScoring(); }
    @Override public HintProvider createHintProvider() { return new NoHint(); }

    static class SequentialRoundGenerator implements RoundGenerator {
        @Override public Movie nextMovie(java.util.List<Movie> pool) { return pool.get(0); }
    }
    static class NoScoring implements ScoringRule {
        @Override public int score(boolean success) { return 0; }
    }
    static class NoHint implements HintProvider {
        @Override public String hintFor(Movie movie) { return ""; }
    }
}
