package com.cameo.server.factory;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Movie;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class GameModeFactoryTest {
    private final Movie movie = new Movie(1, "Alien", List.of("Sci-Fi"), 8.4, 117, "En el espacio...");

    @ParameterizedTest
    @EnumSource(GameModeType.class)
    void factoryMatchesModeAndCreatesFullFamily(GameModeType mode) {
        GameModeFactory f = GameModeFactories.forMode(mode);
        assertEquals(mode, f.getMode());
        assertNotNull(f.createRoundGenerator());
        assertNotNull(f.createScoringRule());
        assertNotNull(f.createHintProvider());
        assertSame(movie, f.createRoundGenerator().nextMovie(List.of(movie)));
    }

    @Test
    void familiesDifferBetweenModes() {
        GameModeFactory match = GameModeFactories.forMode(GameModeType.MATCH);
        GameModeFactory cine = GameModeFactories.forMode(GameModeType.CINEPHILE);
        GameModeFactory imp = GameModeFactories.forMode(GameModeType.IMPOSTOR);
        assertNotEquals(cine.createScoringRule().getClass(), imp.createScoringRule().getClass());
        assertNotEquals(match.createHintProvider().getClass(), cine.createHintProvider().getClass());
        assertNotEquals(cine.createRoundGenerator().getClass(), imp.createRoundGenerator().getClass());
    }

    @Test
    void scoringAndHintsAreCoherentPerMode() {
        assertEquals(0, GameModeFactories.forMode(GameModeType.MATCH).createScoringRule().score(true));
        assertEquals(10, GameModeFactories.forMode(GameModeType.CINEPHILE).createScoringRule().score(true));
        assertEquals(0, GameModeFactories.forMode(GameModeType.CINEPHILE).createScoringRule().score(false));
        assertEquals(5, GameModeFactories.forMode(GameModeType.IMPOSTOR).createScoringRule().score(true));
        String hint = GameModeFactories.forMode(GameModeType.IMPOSTOR).createHintProvider().hintFor(movie);
        assertFalse(hint.contains("Alien"));
        assertTrue(hint.contains("Sci-Fi"));
    }
}
