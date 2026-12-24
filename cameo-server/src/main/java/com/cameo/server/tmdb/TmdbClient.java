package com.cameo.server.tmdb;

import com.cameo.common.model.Actor;
import com.cameo.common.model.Movie;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Cliente de la API v3 de TMDB. La clave se lee de la variable de entorno {@code TMDB_API_KEY}
 * y nunca aparece en mensajes de error. En los listados TMDB no devuelve {@code runtime}:
 * esas películas tienen {@code runtimeMinutes = 0}.
 */
public class TmdbClient implements MovieRepository {
    public static final String ENV_API_KEY = "TMDB_API_KEY";
    public static final String DEFAULT_BASE_URL = "https://api.themoviedb.org/3";
    static final String LANGUAGE = "es-ES";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** Géneros estándar de TMDB (nombres en es-ES). */
    static final Map<Integer, String> GENRES = Map.ofEntries(
            Map.entry(28, "Acción"), Map.entry(12, "Aventura"), Map.entry(16, "Animación"),
            Map.entry(35, "Comedia"), Map.entry(80, "Crimen"), Map.entry(99, "Documental"),
            Map.entry(18, "Drama"), Map.entry(10751, "Familia"), Map.entry(14, "Fantasía"),
            Map.entry(36, "Historia"), Map.entry(27, "Terror"), Map.entry(10402, "Música"),
            Map.entry(9648, "Misterio"), Map.entry(10749, "Romance"), Map.entry(878, "Ciencia ficción"),
            Map.entry(10770, "Película de TV"), Map.entry(53, "Suspense"), Map.entry(10752, "Bélica"),
            Map.entry(37, "Western"));

    private final HttpClient http;
    private final String apiKey;
    private final String baseUrl;

    public TmdbClient(HttpClient http, String apiKey) {
        this(http, apiKey, DEFAULT_BASE_URL);
    }

    public TmdbClient(HttpClient http, String apiKey, String baseUrl) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "La variable de entorno " + ENV_API_KEY + " no está definida o está vacía");
        }
        this.http = http;
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
    }

    public static TmdbClient fromEnvironment() {
        return fromEnvironment(System::getenv, HttpClient.newBuilder().connectTimeout(TIMEOUT).build());
    }

    public static TmdbClient fromEnvironment(UnaryOperator<String> env, HttpClient http) {
        return new TmdbClient(http, env.apply(ENV_API_KEY));
    }

    @Override
    public List<Movie> fetchPopularMovies(int page) {
        JsonNode root = get("/movie/popular", Map.of("page", String.valueOf(page)), false);
        return parseMovieList(root);
    }

    @Override
    public Optional<Movie> fetchMovieById(long id) {
        JsonNode root = get("/movie/" + id, Map.of(), true);
        return root == null ? Optional.empty() : Optional.of(parseMovie(root));
    }

    @Override
    public List<Actor> fetchMovieCast(long movieId) {
        JsonNode root = get("/movie/" + movieId + "/credits", Map.of(), false);
        JsonNode cast = root.path("cast");
        if (!cast.isArray()) {
            throw new TmdbApiException("Respuesta de TMDB inesperada: falta 'cast'");
        }
        List<Actor> actors = new ArrayList<>();
        for (JsonNode a : cast) {
            actors.add(new Actor(a.path("id").asLong(), a.path("name").asText("")));
        }
        return List.copyOf(actors);
    }

    @Override
    public List<Movie> searchMovies(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        return parseMovieList(get("/search/movie", Map.of("query", query), false));
    }

    // ---------- HTTP ----------

    /** @return el JSON, o null si {@code nullOn404} y la respuesta fue 404. */
    private JsonNode get(String path, Map<String, String> params, boolean nullOn404) {
        HttpRequest request = HttpRequest.newBuilder(buildUri(path, params))
                .timeout(TIMEOUT).GET().header("Accept", "application/json").build();
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TmdbApiException("Llamada a TMDB interrumpida");
        } catch (IOException e) {
            // Sin 'cause': podría arrastrar la URL con la API key.
            throw new TmdbApiException("Fallo de red al llamar a TMDB (" + e.getClass().getSimpleName() + ")");
        }
        int status = response.statusCode();
        if (status == 404 && nullOn404) {
            return null;
        }
        if (status < 200 || status >= 300) {
            throw new TmdbApiException("TMDB respondió con HTTP " + status, status);
        }
        try {
            return MAPPER.readTree(response.body());
        } catch (IOException e) {
            throw new TmdbApiException("JSON de TMDB inválido", e);
        }
    }

    private URI buildUri(String path, Map<String, String> params) {
        Map<String, String> all = new LinkedHashMap<>();
        all.put("api_key", apiKey);
        all.put("language", LANGUAGE);
        all.putAll(params);
        String qs = all.entrySet().stream()
                .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        return URI.create(baseUrl + path + "?" + qs);
    }

    // ---------- Mapeo ----------

    private List<Movie> parseMovieList(JsonNode root) {
        JsonNode results = root == null ? null : root.path("results");
        if (results == null || !results.isArray()) {
            throw new TmdbApiException("Respuesta de TMDB inesperada: falta 'results'");
        }
        List<Movie> movies = new ArrayList<>();
        for (JsonNode n : results) {
            movies.add(parseMovie(n));
        }
        return List.copyOf(movies);
    }

    private Movie parseMovie(JsonNode n) {
        if (!n.hasNonNull("id")) {
            throw new TmdbApiException("Respuesta de TMDB inesperada: película sin 'id'");
        }
        return new Movie(n.get("id").asLong(), n.path("title").asText(""), parseGenres(n),
                n.path("vote_average").asDouble(0), n.path("runtime").asInt(0),
                n.path("overview").asText(""), parseYear(n.path("release_date").asText("")));
    }

    /** "1999-03-30" → 1999; vacío o mal formado → 0. */
    private static int parseYear(String releaseDate) {
        if (releaseDate.length() < 4) {
            return 0;
        }
        try {
            return Integer.parseInt(releaseDate.substring(0, 4));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private List<String> parseGenres(JsonNode n) {
        List<String> names = new ArrayList<>();
        if (n.path("genres").isArray()) {
            n.get("genres").forEach(g -> names.add(g.path("name").asText()));
        } else if (n.path("genre_ids").isArray()) {
            n.get("genre_ids").forEach(id -> {
                String name = GENRES.get(id.asInt());
                if (name != null) {
                    names.add(name);
                }
            });
        }
        return names;
    }
}
