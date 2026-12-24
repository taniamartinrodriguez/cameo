package com.cameo.common.model;

import java.util.List;

/** Película del dominio. Inmutable. */
public record Movie(long id, String title, List<String> genres, double rating,
                    int runtimeMinutes, String overview) {
    public Movie {
        genres = genres == null ? List.of() : List.copyOf(genres);
    }
}
