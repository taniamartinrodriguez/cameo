package com.cameo.server.factory;

import com.cameo.common.model.Actor;
import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Movie;
import com.cameo.server.decorator.BaseOverviewHint;
import com.cameo.server.decorator.HintText;
import com.cameo.server.decorator.MaskNumbersHintDecorator;
import com.cameo.server.decorator.MaskTitleHintDecorator;
import com.cameo.server.decorator.TruncateHintDecorator;
import com.cameo.server.tmdb.MovieRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/** Cinephile Challenge: pistas progresivas, puntos por pocas pistas y reto del actor intruso. */
public class CinephileModeFactory implements GameModeFactory {
    static final int LEVEL1_MAX_CHARS = 60;
    private static final int MAX_TARGETS = 5;
    private static final int MAX_DONORS = 5;

    private final MovieRepository repository;
    private final Random random;

    public CinephileModeFactory(MovieRepository repository) {
        this(repository, new Random());
    }

    public CinephileModeFactory(MovieRepository repository, Random random) {
        this.repository = repository;
        this.random = random;
    }

    @Override public GameModeType getMode() { return GameModeType.CINEPHILE; }

    @Override public CinephileRoundGenerator createRoundGenerator() {
        return new CinephileGenerator(repository, random);
    }
    @Override public ScoringRule createScoringRule() { return new HintBasedScoring(); }
    @Override public HintProvider createHintProvider() { return new ProgressiveSynopsisHint(); }

    /** 30 / 20 / 10 puntos según el nivel de pista más alto usado; fallo = 0. */
    static class HintBasedScoring implements ScoringRule {
        @Override
        public int score(boolean success, int hintsUsed) {
            if (hintsUsed < 1) throw new IllegalArgumentException("hintsUsed debe ser >= 1");
            if (!success) return 0;
            return switch (Math.min(hintsUsed, 3)) {
                case 1 -> 30;
                case 2 -> 20;
                default -> 10;
            };
        }
    }

    /** Nivel 1: censurada y truncada; 2: censurada; 3: sinopsis completa (Decorador de la Spec 02). */
    static class ProgressiveSynopsisHint implements HintProvider {
        private final HintText censored =
                new MaskNumbersHintDecorator(new MaskTitleHintDecorator(new BaseOverviewHint()));
        private final HintText level1 = new TruncateHintDecorator(censored, LEVEL1_MAX_CHARS);
        private final HintText level3 = new BaseOverviewHint();

        @Override public int maxLevel() { return 3; }

        @Override
        public String hintFor(Movie movie, int level) {
            return switch (level) {
                case 1 -> level1.render(movie);
                case 2 -> censored.render(movie);
                case 3 -> level3.render(movie);
                default -> throw new IllegalArgumentException("Nivel de pista inválido: " + level);
            };
        }
    }

    static class CinephileGenerator extends RandomPopularRoundGenerator implements CinephileRoundGenerator {
        CinephileGenerator(MovieRepository repository, Random random) {
            super(repository, random);
        }

        @Override
        protected boolean eligible(Movie movie) {
            return movie.overview() != null && !movie.overview().isBlank();
        }

        @Override
        public IntruderChallenge generateIntruderChallenge() {
            List<Movie> pool = new ArrayList<>();
            Set<Long> seen = new HashSet<>();
            for (int page = 1; page <= MAX_PAGE; page++) {
                for (Movie m : pool(page)) {
                    if (seen.add(m.id())) pool.add(m);
                }
            }
            Collections.shuffle(pool, random);

            int targetsTried = 0;
            for (Movie target : pool) {
                if (targetsTried >= MAX_TARGETS) break;
                List<Actor> cast = distinct(repository.fetchMovieCast(target.id()));
                if (cast.size() < 3) continue;
                targetsTried++;

                Actor intruder = findIntruder(target, pool, cast);
                if (intruder == null) continue;

                List<Actor> shuffled = new ArrayList<>(cast);
                Collections.shuffle(shuffled, random);
                List<Actor> options = new ArrayList<>(shuffled.subList(0, 3));
                options.add(intruder);
                Collections.shuffle(options, random);
                return new IntruderChallenge(target, options, intruder);
            }
            throw new IllegalStateException("No hay reparto suficiente para generar el reto del intruso");
        }

        private Actor findIntruder(Movie target, List<Movie> pool, List<Actor> realCast) {
            Set<Long> realIds = new HashSet<>();
            Set<String> realNames = new HashSet<>();
            realCast.forEach(a -> {
                realIds.add(a.id());
                realNames.add(a.name().toLowerCase(Locale.ROOT));
            });
            int donors = 0;
            for (Movie other : pool) {
                if (other.id() == target.id()) continue;
                if (donors++ >= MAX_DONORS) break;
                List<Actor> candidates = new ArrayList<>();
                for (Actor a : repository.fetchMovieCast(other.id())) {
                    if (!realIds.contains(a.id()) && !realNames.contains(a.name().toLowerCase(Locale.ROOT))) {
                        candidates.add(a);
                    }
                }
                if (!candidates.isEmpty()) {
                    return candidates.get(random.nextInt(candidates.size()));
                }
            }
            return null;
        }

        private static List<Actor> distinct(List<Actor> cast) {
            Set<Long> ids = new HashSet<>();
            return cast.stream().filter(a -> ids.add(a.id())).toList();
        }
    }
}
