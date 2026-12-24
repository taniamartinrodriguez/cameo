package com.cameo.server.factory;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Movie;
import com.cameo.server.support.StubMovieRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class GameModeFactoryTest {
    private final Movie movie = new Movie(1, "Alien", List.of("Sci-Fi"), 8.4, 117, "En el espacio...", 1979);
    private final StubMovieRepository repo = new StubMovieRepository().withPopular(1, movie);

    @ParameterizedTest
    @EnumSource(GameModeType.class)
    void factoryMatchesModeAndCreatesFullFamily(GameModeType mode) {
        GameModeFactory f = GameModeFactories.forMode(mode, repo);
        assertEquals(mode, f.getMode());
        assertNotNull(f.createRoundGenerator());
        assertNotNull(f.createScoringRule());
        assertNotNull(f.createHintProvider());
        assertSame(movie, f.createRoundGenerator().nextMovie());
    }

    @Test
    void familiesDifferBetweenModes() {
        GameModeFactory match = GameModeFactories.forMode(GameModeType.MATCH, repo);
        GameModeFactory cine = GameModeFactories.forMode(GameModeType.CINEPHILE, repo);
        GameModeFactory imp = GameModeFactories.forMode(GameModeType.IMPOSTOR, repo);
        assertNotEquals(cine.createScoringRule().getClass(), imp.createScoringRule().getClass());
        assertNotEquals(match.createHintProvider().getClass(), cine.createHintProvider().getClass());
        assertNotEquals(cine.createRoundGenerator().getClass(), imp.createRoundGenerator().getClass());
        assertNotEquals(match.createRoundGenerator().getClass(), imp.createRoundGenerator().getClass());
    }

    @Test
    void cinephileFactoryExposesIntruderCapableGenerator() {
        assertInstanceOf(CinephileRoundGenerator.class,
                GameModeFactories.forMode(GameModeType.CINEPHILE, repo).createRoundGenerator());
        assertInstanceOf(MatchRoundGenerator.class,
                GameModeFactories.forMode(GameModeType.MATCH, repo).createRoundGenerator());
    }

    @Test
    void scoringAndHintsAreCoherentPerMode() {
        assertEquals(0, GameModeFactories.forMode(GameModeType.MATCH, repo).createScoringRule().score(true));
        assertEquals(10, GameModeFactories.forMode(GameModeType.CINEPHILE, repo).createScoringRule().score(true));
        assertEquals(30, GameModeFactories.forMode(GameModeType.CINEPHILE, repo).createScoringRule().score(true, 1));
        assertEquals(5, GameModeFactories.forMode(GameModeType.IMPOSTOR, repo).createScoringRule().score(true));
        String hint = GameModeFactories.forMode(GameModeType.IMPOSTOR, repo).createHintProvider().hintFor(movie);
        assertFalse(hint.contains("Alien"));
        assertTrue(hint.contains("Sci-Fi"));
    }
}
