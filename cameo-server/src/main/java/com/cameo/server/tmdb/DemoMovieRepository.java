package com.cameo.server.tmdb;

import com.cameo.common.model.Actor;
import com.cameo.common.model.Movie;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Repositorio en memoria para el modo {@code --demo}: no usa red ni API key. Datos de ejemplo. */
public class DemoMovieRepository implements MovieRepository {
    private static final int PAGE_SIZE = 5;

    private static final Actor KEANU = new Actor(6384, "Keanu Reeves");
    private static final Actor DICAPRIO = new Actor(6193, "Leonardo DiCaprio");
    private static final Actor WEAVER = new Actor(10205, "Sigourney Weaver");

    private static final List<Movie> MOVIES = List.of(
            new Movie(603, "Matrix", List.of("Acción", "Ciencia ficción"), 8.2, 136,
                    "En 1999 un programador descubre que Matrix es una simulación y se une a la resistencia.", 1999),
            new Movie(238, "El Padrino", List.of("Drama", "Crimen"), 8.7, 175,
                    "La familia Corleone lucha por conservar su poder en la Nueva York de 1945.", 1972),
            new Movie(680, "Pulp Fiction", List.of("Suspense", "Crimen"), 8.5, 154,
                    "Varias historias de gánsteres se cruzan en Los Ángeles durante 1994.", 1994),
            new Movie(597, "Titanic", List.of("Drama", "Romance"), 7.9, 194,
                    "Un joven artista y una pasajera de primera clase se enamoran en 1912 a bordo del Titanic.", 1997),
            new Movie(98, "Gladiator", List.of("Acción", "Drama"), 8.2, 155,
                    "Un general romano traicionado busca venganza como gladiador en el año 180.", 2000),
            new Movie(27205, "Origen", List.of("Ciencia ficción", "Acción"), 8.4, 148,
                    "Un ladrón de sueños recibe el encargo imposible de plantar una idea en la mente de un heredero.", 2010),
            new Movie(8587, "El Rey León", List.of("Animación", "Familia"), 8.3, 88,
                    "Un joven león huye tras la muerte de su padre y debe volver para reclamar su reino.", 1994),
            new Movie(348, "Alien", List.of("Terror", "Ciencia ficción"), 8.1, 117,
                    "La tripulación de una nave comercial despierta a una criatura letal en 1979... o eso cuentan.", 1979),
            new Movie(496243, "Parásitos", List.of("Comedia", "Suspense", "Drama"), 8.5, 132,
                    "Una familia pobre se infiltra poco a poco en la vida de otra muy adinerada.", 2019),
            new Movie(194, "Amélie", List.of("Comedia", "Romance"), 8.0, 122,
                    "Una camarera parisina decide mejorar en secreto la vida de quienes la rodean.", 2001));

    private static final Map<Long, List<Actor>> CASTS = Map.of(
            603L, List.of(KEANU, new Actor(530, "Carrie-Anne Moss"), new Actor(2975, "Laurence Fishburne"),
                    new Actor(1331, "Hugo Weaving")),
            238L, List.of(new Actor(3084, "Marlon Brando"), new Actor(1158, "Al Pacino"),
                    new Actor(3085, "James Caan"), new Actor(3087, "Robert Duvall")),
            680L, List.of(new Actor(8891, "John Travolta"), new Actor(2231, "Samuel L. Jackson"),
                    new Actor(139, "Uma Thurman"), new Actor(62, "Bruce Willis")),
            597L, List.of(DICAPRIO, new Actor(204, "Kate Winslet"), new Actor(1954, "Billy Zane"),
                    new Actor(1234, "Kathy Bates")),
            98L, List.of(new Actor(934, "Russell Crowe"), new Actor(73421, "Joaquin Phoenix"),
                    new Actor(9015, "Connie Nielsen"), new Actor(7053, "Oliver Reed")),
            27205L, List.of(DICAPRIO, new Actor(24045, "Joseph Gordon-Levitt"), new Actor(27578, "Elliot Page"),
                    new Actor(2524, "Tom Hardy")),
            8587L, List.of(new Actor(1100, "Matthew Broderick"), new Actor(2296, "Jeremy Irons"),
                    new Actor(15152, "James Earl Jones"), new Actor(12074, "Nathan Lane")),
            348L, List.of(WEAVER, new Actor(2410, "Tom Skerritt"), new Actor(5469, "John Hurt"),
                    new Actor(5470, "Ian Holm")),
            496243L, List.of(new Actor(20738, "Song Kang-ho"), new Actor(1241540, "Lee Sun-kyun"),
                    new Actor(1241541, "Cho Yeo-jeong"), new Actor(1241542, "Choi Woo-shik")),
            194L, List.of(new Actor(1459, "Audrey Tautou"), new Actor(1458, "Mathieu Kassovitz"),
                    new Actor(1460, "Rufus"), new Actor(1461, "Yolande Moreau")));

    @Override
    public List<Movie> fetchPopularMovies(int page) {
        int from = (page - 1) * PAGE_SIZE;
        if (page < 1 || from >= MOVIES.size()) {
            return List.of();
        }
        return MOVIES.subList(from, Math.min(from + PAGE_SIZE, MOVIES.size()));
    }

    @Override
    public Optional<Movie> fetchMovieById(long id) {
        return MOVIES.stream().filter(m -> m.id() == id).findFirst();
    }

    @Override
    public List<Actor> fetchMovieCast(long movieId) {
        return CASTS.getOrDefault(movieId, List.of());
    }

    @Override
    public List<Movie> searchMovies(String query) {
        String q = query.toLowerCase(Locale.ROOT);
        return MOVIES.stream().filter(m -> m.title().toLowerCase(Locale.ROOT).contains(q)).toList();
    }
}
