package com.cameo.server.factory;

/** Generador de rondas de Cinephile Challenge. */
public interface CinephileRoundGenerator extends RoundGenerator {
    /** @throws IllegalStateException si no hay datos suficientes para montar el reto. */
    IntruderChallenge generateIntruderChallenge();
}
