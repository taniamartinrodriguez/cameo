package com.cameo.server.decorator;

import com.cameo.common.model.Movie;

/** Componente del patrón Decorador para pistas de texto (modo CINEPHILE). */
public interface HintText {
    String render(Movie movie);
}
