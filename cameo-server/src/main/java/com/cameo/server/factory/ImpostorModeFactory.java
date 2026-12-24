package com.cameo.server.factory;

import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Movie;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Impostor de Cine: película aleatoria, 5 puntos por acierto, pista vaga por género. */
public class ImpostorModeFactory implements GameModeFactory {
    @Override public GameModeType getMode() { return GameModeType.IMPOSTOR; }

    @Override public RoundGenerator createRoundGenerator() { return new RandomRoundGenerator(); }
    @Override public ScoringRule createScoringRule() { return new SocialScoring(); }
    @Override public HintProvider createHintProvider() { return new VagueGenreHint(); }

    static class RandomRoundGenerator implements RoundGenerator {
        @Override public Movie nextMovie(List<Movie> pool) {
            return pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        }
    }
    static class SocialScoring implements ScoringRule {
        @Override public int score(boolean success) { return success ? 5 : 0; }
    }
    static class VagueGenreHint implements HintProvider {
        @Override public String hintFor(Movie movie) {
            return movie.genres().isEmpty() ? "Una película"
                    : "Es una película de " + movie.genres().get(0);
        }
    }
}
