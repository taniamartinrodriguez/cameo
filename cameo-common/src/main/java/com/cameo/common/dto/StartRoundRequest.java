package com.cameo.common.dto;

/** Filtros opcionales (solo MATCH): género, nota mínima y duración máxima. */
public record StartRoundRequest(String playerId, String genre, Double minRating,
                                Integer maxDurationMinutes) { }
