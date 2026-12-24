package com.cameo.server.factory;

import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Movie;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Cinephile Challenge: película aleatoria, 10 puntos por acierto, pista = sinopsis. */
public class CinephileModeFactory implements GameModeFactory {
    @Override public GameModeType getMode() { return GameModeType.CINEPHILE; }

    @Override public RoundGenerator createRoundGenerator() { return new RandomRoundGenerator(); }
    @Override public ScoringRule createScoringRule() { return new QuizScoring(); }
    @Override public HintProvider createHintProvider() { return new SynopsisHint(); }

    static class RandomRoundGenerator implements RoundGenerator {
        @Override public Movie nextMovie(List<Movie> pool) {
            return pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        }
    }
    static class QuizScoring implements ScoringRule {
        @Override public int score(boolean success) { return success ? 10 : 0; }
    }
    static class SynopsisHint implements HintProvider {
        @Override public String hintFor(Movie movie) { return movie.overview(); }
    }
}
