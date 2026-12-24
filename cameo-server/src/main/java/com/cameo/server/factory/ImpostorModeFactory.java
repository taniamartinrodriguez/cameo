package com.cameo.server.factory;

import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Movie;
import com.cameo.server.tmdb.MovieRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Impostor de Cine: pista vaga (primer género + década) que nunca contiene el título. */
public class ImpostorModeFactory implements GameModeFactory {
    private static final String UNAVAILABLE = "¿?";

    private final MovieRepository repository;
    private final Random random;

    public ImpostorModeFactory(MovieRepository repository) {
        this(repository, new Random());
    }

    public ImpostorModeFactory(MovieRepository repository, Random random) {
        this.repository = repository;
        this.random = random;
    }

    @Override public GameModeType getMode() { return GameModeType.IMPOSTOR; }

    @Override public RoundGenerator createRoundGenerator() {
        return new RandomPopularRoundGenerator(repository, random);
    }
    @Override public ScoringRule createScoringRule() { return new SocialScoring(); }
    @Override public HintProvider createHintProvider() { return new SafeVagueHint(); }

    static class SocialScoring implements ScoringRule {
        @Override public int score(boolean success, int hintsUsed) { return success ? 5 : 0; }
    }

    static class SafeVagueHint implements HintProvider {
        @Override public int maxLevel() { return 1; }

        @Override
        public String hintFor(Movie movie, int level) {
            if (level != 1) throw new IllegalArgumentException("Nivel de pista inválido: " + level);
            String genre = movie.genres().stream().filter(g -> g != null && !g.isBlank())
                    .findFirst().orElse(null);
            String decade = movie.releaseYear() > 0 ? decadeText(movie.releaseYear()) : null;

            // De más a menos informativa; se devuelve la primera que no contenga el título.
            List<String> candidates = new ArrayList<>();
            if (genre != null && decade != null) candidates.add("Es una película de " + genre + " " + decade);
            if (genre != null) candidates.add("Es una película de " + genre);
            if (decade != null) candidates.add("Es una película " + decade);
            candidates.add("Es una película");

            String title = movie.title() == null ? "" : movie.title().strip().toLowerCase(Locale.ROOT);
            for (String c : candidates) {
                if (title.isEmpty() || !c.toLowerCase(Locale.ROOT).contains(title)) {
                    return c;
                }
            }
            return UNAVAILABLE;
        }

        /** 1994 → "de los años 90"; 2005 → "de los años 2000". */
        private static String decadeText(int year) {
            int decade = year / 10 * 10;
            return "de los años " + (decade >= 2000 ? decade : decade % 100);
        }
    }
}
