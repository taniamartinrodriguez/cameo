package com.cameo.common.model;

import java.util.List;

/** Película del dominio. Inmutable. {@code releaseYear == 0} significa "desconocido". */
public record Movie(long id, String title, List<String> genres, double rating,
                    int runtimeMinutes, String overview, int releaseYear) {
    public Movie {
        genres = genres == null ? List.of() : List.copyOf(genres);
    }

    /** Constructor de conveniencia sin año de estreno. */
    public Movie(long id, String title, List<String> genres, double rating,
                 int runtimeMinutes, String overview) {
        this(id, title, genres, rating, runtimeMinutes, overview, 0);
    }
}
