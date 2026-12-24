package com.cameo.server.decorator;

import com.cameo.common.model.Movie;

/** Devuelve la sinopsis tal cual. */
public class BaseOverviewHint implements HintText {
    @Override
    public String render(Movie movie) {
        return movie.overview() == null ? "" : movie.overview();
    }
}
