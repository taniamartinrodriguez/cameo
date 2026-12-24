package com.cameo.server.tmdb;

import com.cameo.common.model.Actor;
import com.cameo.common.model.Movie;
import java.util.List;
import java.util.Optional;

/** Fuente de datos de películas. Nota: en listados TMDB no informa de la duración (runtimeMinutes = 0). */
public interface MovieRepository {
    List<Movie> fetchPopularMovies(int page);

    Optional<Movie> fetchMovieById(long id);

    List<Actor> fetchMovieCast(long movieId);

    List<Movie> searchMovies(String query);
}
