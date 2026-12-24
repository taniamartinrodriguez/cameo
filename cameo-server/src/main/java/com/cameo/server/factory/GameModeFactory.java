package com.cameo.server.factory;

import com.cameo.common.model.GameModeType;

/** Abstract Factory: familia de objetos de un modo de juego. */
public interface GameModeFactory {
    GameModeType getMode();
    RoundGenerator createRoundGenerator();
    ScoringRule createScoringRule();
    HintProvider createHintProvider();
}
