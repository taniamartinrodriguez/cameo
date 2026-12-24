package com.cameo.server.factory;

/** Producto abstracto: puntos según el resultado y las pistas usadas. */
public interface ScoringRule {
    /** @param hintsUsed nivel de pista más alto consultado (1 = solo la primera). */
    int score(boolean success, int hintsUsed);

    /** Equivale a haber usado todas las pistas. */
    default int score(boolean success) {
        return score(success, Integer.MAX_VALUE);
    }
}
