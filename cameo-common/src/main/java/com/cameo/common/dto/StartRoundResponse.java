package com.cameo.common.dto;

import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Movie;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * Estado de inicio de ronda visto por UN jugador. Campos según modo:
 * MATCH → candidates; IMPOSTOR → role (+ movieId/title si CREW, hint si IMPOSTOR);
 * CINEPHILE → hint, hintLevel y maxLevel (nunca el título).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StartRoundResponse(GameModeType mode, List<Movie> candidates, String role,
                                 Long movieId, String title, String hint,
                                 Integer hintLevel, Integer maxLevel) { }
