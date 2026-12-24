package com.cameo.server.factory;

/** Producto abstracto: puntos según el resultado de una acción. */
public interface ScoringRule {
    int score(boolean success);
}
