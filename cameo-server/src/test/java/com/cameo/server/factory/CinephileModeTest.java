package com.cameo.server.factory;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.model.Actor;
import com.cameo.common.model.Movie;
import com.cameo.server.support.StubMovieRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CinephileModeTest {
    private static final String OVERVIEW =
            "En 1999 Matrix revela a Neo que el mundo es una simulacion creada por las maquinas en 2199.";
    private final Movie matrix = new Movie(1, "Matrix", List.of("Acción"), 8.2, 136, OVERVIEW, 1999);
    private final Movie other = new Movie(2, "Alien", List.of("Terror"), 8.0, 117, "Una nave.", 1979);
    private final Movie third = new Movie(3, "Heat", List.of("Crimen"), 8.0, 170, "Un robo.", 1995);

    private final Actor a1 = new Actor(10, "Keanu Reeves"), a2 = new Actor(11, "Carrie-Anne Moss"),
            a3 = new Actor(12, "Hugo Weaving"), a4 = new Actor(13, "Joe Pantoliano");
    private final Actor s1 = new Actor(20, "Sigourney Weaver"), s2 = new Actor(21, "Tom Skerritt");
    private final Actor h1 = new Actor(30, "Al Pacino");

    private CinephileModeFactory factory() {
        return new CinephileModeFactory(new StubMovieRepository());
    }

    // ---------- pistas ----------
    @Test
    void level1HidesTitleAndNumbersAndIsTruncated() {
        String hint = factory().createHintProvider().hintFor(matrix, 1);
        assertFalse(hint.toLowerCase().contains("matrix"));
        assertFalse(hint.matches(".*\\d.*"));
        assertTrue(hint.endsWith("..."));
        assertTrue(hint.contains("[####]"));
    }

    @Test
    void levelsAreProgressivelyMoreRevealing() {
        HintProvider p = factory().createHintProvider();
        String l1 = p.hintFor(matrix, 1), l2 = p.hintFor(matrix, 2), l3 = p.hintFor(matrix, 3);
        assertTrue(l1.length() < l2.length());
        assertNotEquals(l2, l3); // el 3 revela título y números que el 2 oculta
        assertEquals(OVERVIEW, l3);
        assertFalse(l2.toLowerCase().contains("matrix"));
        assertFalse(l2.matches(".*\\d.*"));
        assertTrue(l3.contains("Matrix") && l3.contains("1999"));
    }

    @Test
    void defaultHintIsLevelOneAndMaxLevelIsThree() {
        HintProvider p = factory().createHintProvider();
        assertEquals(3, p.maxLevel());
        assertEquals(p.hintFor(matrix, 1), p.hintFor(matrix));
    }

    @Test
    void invalidLevelsAreRejected() {
        HintProvider p = factory().createHintProvider();
        assertThrows(IllegalArgumentException.class, () -> p.hintFor(matrix, 0));
        assertThrows(IllegalArgumentException.class, () -> p.hintFor(matrix, 4));
    }

    // ---------- puntuación ----------
    @Test
    void fewerHintsMeansMorePoints() {
        ScoringRule r = factory().createScoringRule();
        assertEquals(30, r.score(true, 1));
        assertEquals(20, r.score(true, 2));
        assertEquals(10, r.score(true, 3));
        assertTrue(r.score(true, 1) > r.score(true, 2) && r.score(true, 2) > r.score(true, 3));
    }

    @Test
    void failureScoresZeroAndHintsAboveMaxAreClamped() {
        ScoringRule r = factory().createScoringRule();
        assertEquals(0, r.score(false, 1));
        assertEquals(10, r.score(true, 99));
        assertEquals(10, r.score(true));
        assertThrows(IllegalArgumentException.class, () -> r.score(true, 0));
    }

    // ---------- rondas ----------
    @Test
    void nextMovieComesFromRepositoryAndSkipsMoviesWithoutOverview() {
        Movie blank = new Movie(9, "Sin sinopsis", List.of(), 5, 90, "  ");
        StubMovieRepository repo = new StubMovieRepository().withPopular(1, blank, matrix);
        CinephileRoundGenerator gen = new CinephileModeFactory(repo, new Random(1)).createRoundGenerator();
        for (int i = 0; i < 30; i++) assertEquals(matrix, gen.nextMovie());
    }

    @Test
    void nextMovieFailsWhenNothingIsAvailable() {
        CinephileRoundGenerator gen =
                new CinephileModeFactory(new StubMovieRepository(), new Random(1)).createRoundGenerator();
        assertThrows(IllegalStateException.class, gen::nextMovie);
    }

    // ---------- actor intruso ----------
    private StubMovieRepository richRepo() {
        return new StubMovieRepository()
                .withPopular(1, matrix, other, third)
                .withCast(1, a1, a2, a3, a4)
                .withCast(2, s1, s2)
                .withCast(3, h1);
    }

    @Test
    void challengeHasThreeRealActorsAndOneIntruderNotInCast() {
        for (long seed = 0; seed < 50; seed++) {
            IntruderChallenge c = new CinephileModeFactory(richRepo(), new Random(seed))
                    .createRoundGenerator().generateIntruderChallenge();
            assertEquals(matrix, c.movie()); // única con reparto >= 3
            assertEquals(4, c.options().size());
            assertEquals(4, new HashSet<>(c.options()).size());

            Set<Actor> realCast = Set.of(a1, a2, a3, a4);
            long real = c.options().stream().filter(realCast::contains).count();
            assertEquals(3, real);
            assertFalse(realCast.contains(c.intruder()));
            assertTrue(Set.of(s1, s2, h1).contains(c.intruder()));
            assertTrue(c.isIntruder(c.intruder().id()));
            assertEquals(1, c.options().stream().filter(a -> c.isIntruder(a.id())).count());
        }
    }

    @Test
    void intruderIsNeverAnActorWhoAlsoStarsInTheMovieEvenWithDifferentIdOrCase() {
        // 'other' lista a un actor con distinto id pero mismo nombre que a1 (mismo nombre en minúsculas)
        Actor sameNameDifferentId = new Actor(777, "KEANU REEVES");
        StubMovieRepository repo = new StubMovieRepository()
                .withPopular(1, matrix, other)
                .withCast(1, a1, a2, a3)
                .withCast(2, sameNameDifferentId, a2, s1);
        for (long seed = 0; seed < 30; seed++) {
            IntruderChallenge c = new CinephileModeFactory(repo, new Random(seed))
                    .createRoundGenerator().generateIntruderChallenge();
            assertEquals(s1, c.intruder());
        }
    }

    @Test
    void sameSeedGivesSameChallenge() {
        IntruderChallenge x = new CinephileModeFactory(richRepo(), new Random(7))
                .createRoundGenerator().generateIntruderChallenge();
        IntruderChallenge y = new CinephileModeFactory(richRepo(), new Random(7))
                .createRoundGenerator().generateIntruderChallenge();
        assertEquals(x, y);
    }

    @Test
    void challengeFailsWithoutEnoughCastOrDonors() {
        StubMovieRepository tiny = new StubMovieRepository()
                .withPopular(1, matrix, other).withCast(1, a1, a2).withCast(2, s1);
        assertThrows(IllegalStateException.class,
                () -> new CinephileModeFactory(tiny).createRoundGenerator().generateIntruderChallenge());

        StubMovieRepository noDonor = new StubMovieRepository()
                .withPopular(1, matrix).withCast(1, a1, a2, a3);
        assertThrows(IllegalStateException.class,
                () -> new CinephileModeFactory(noDonor).createRoundGenerator().generateIntruderChallenge());
    }

    @Test
    void challengeRecordValidatesShape() {
        assertThrows(IllegalArgumentException.class,
                () -> new IntruderChallenge(matrix, List.of(a1, a2, a3), s1));
        assertThrows(IllegalArgumentException.class,
                () -> new IntruderChallenge(matrix, List.of(a1, a2, a3, a4), s1));
    }
}
