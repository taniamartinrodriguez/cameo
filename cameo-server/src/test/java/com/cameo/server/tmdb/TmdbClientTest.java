package com.cameo.server.tmdb;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.model.Actor;
import com.cameo.common.model.Movie;
import java.io.IOException;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TmdbClientTest {
    private static final String KEY = "test-secret-key-123";
    private StubHttpClient http;
    private TmdbClient client;

    @BeforeEach
    void setUp() {
        http = new StubHttpClient();
        client = new TmdbClient(http, KEY);
    }

    private static String fixture(String name) throws IOException {
        try (var in = TmdbClientTest.class.getResourceAsStream("/tmdb/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void parsesPopularMoviesWithGenreIds() throws Exception {
        http.respond(200, fixture("popular.json"));
        List<Movie> movies = client.fetchPopularMovies(1);

        assertEquals(2, movies.size());
        Movie matrix = movies.get(0);
        assertEquals(603, matrix.id());
        assertEquals("Matrix", matrix.title());
        assertEquals(8.2, matrix.rating());
        assertEquals(List.of("Acción", "Ciencia ficción"), matrix.genres());
        assertEquals(0, matrix.runtimeMinutes()); // los listados no traen runtime
        assertEquals(1999, matrix.releaseYear());
        assertEquals(List.of("Drama"), movies.get(1).genres()); // id desconocido ignorado
    }

    @Test
    void parsesMovieDetailWithRuntimeAndGenres() throws Exception {
        http.respond(200, fixture("movie-603.json"));
        Movie m = client.fetchMovieById(603).orElseThrow();
        assertEquals(136, m.runtimeMinutes());
        assertEquals(1999, m.releaseYear());
        assertEquals(List.of("Acción", "Ciencia ficción"), m.genres());
        assertEquals("Un hacker descubre la verdad.", m.overview());
    }

    @Test
    void missingOrMalformedReleaseDateYieldsZero() {
        http.respond(200, "{\"results\":[{\"id\":1,\"title\":\"A\"},"
                + "{\"id\":2,\"title\":\"B\",\"release_date\":\"\"},"
                + "{\"id\":3,\"title\":\"C\",\"release_date\":\"abcd-01-01\"}]}");
        client.fetchPopularMovies(1).forEach(m -> assertEquals(0, m.releaseYear()));
    }

    @Test
    void parsesCredits() throws Exception {
        http.respond(200, fixture("credits-603.json"));
        assertEquals(List.of(new Actor(6384, "Keanu Reeves"), new Actor(2975, "Laurence Fishburne")),
                client.fetchMovieCast(603));
    }

    @Test
    void searchParsesAndEncodesQuery() throws Exception {
        http.respond(200, fixture("search.json"));
        assertEquals(1, client.searchMovies("el señor & los anillos").size());
        String uri = http.lastUri().toString();
        assertTrue(uri.contains("/search/movie?"));
        assertTrue(uri.contains("query=el+se%C3%B1or+%26+los+anillos"), uri);
    }

    @Test
    void blankSearchDoesNotCallApi() {
        assertTrue(client.searchMovies("  ").isEmpty());
        assertTrue(http.requested.isEmpty());
    }

    @Test
    void requestsUseSpanishLanguageKeyAndPage() throws Exception {
        http.respond(200, fixture("popular.json"));
        client.fetchPopularMovies(3);
        String uri = http.lastUri().toString();
        assertTrue(uri.startsWith("https://api.themoviedb.org/3/movie/popular?"), uri);
        assertTrue(uri.contains("language=es-ES"));
        assertTrue(uri.contains("page=3"));
        assertTrue(uri.contains("api_key=" + KEY));
    }

    @Test
    void status401And500ThrowTmdbApiExceptionWithoutLeakingKey() {
        for (int status : new int[] {401, 500}) {
            http.respond(status, "{\"status_message\":\"x\"}");
            TmdbApiException e = assertThrows(TmdbApiException.class, () -> client.fetchPopularMovies(1));
            assertEquals(status, e.getStatusCode());
            assertFalse(e.getMessage().contains(KEY));
        }
    }

    @Test
    void notFoundOnByIdReturnsEmpty() {
        http.respond(404, "{}");
        assertEquals(Optional.empty(), client.fetchMovieById(1));
    }

    @Test
    void notFoundOnOtherEndpointsThrows() {
        http.respond(404, "{}");
        assertThrows(TmdbApiException.class, () -> client.fetchMovieCast(1));
    }

    @Test
    void otherClientErrorsOnByIdThrow() {
        http.respond(401, "{}");
        assertThrows(TmdbApiException.class, () -> client.fetchMovieById(1));
    }

    @Test
    void invalidJsonThrows() {
        http.respond(200, "{not json");
        assertThrows(TmdbApiException.class, () -> client.fetchPopularMovies(1));
    }

    @Test
    void unexpectedShapeThrows() {
        http.respond(200, "{\"foo\":1}");
        assertThrows(TmdbApiException.class, () -> client.fetchPopularMovies(1));
        assertThrows(TmdbApiException.class, () -> client.fetchMovieCast(1));
    }

    @Test
    void timeoutAndIoErrorsThrowWithoutLeakingKey() {
        http.failure = new HttpTimeoutException("request timed out " + KEY);
        TmdbApiException e = assertThrows(TmdbApiException.class, () -> client.fetchPopularMovies(1));
        assertFalse(e.getMessage().contains(KEY));
        assertNull(e.getCause());
    }

    @Test
    void missingOrBlankApiKeyThrowsIllegalState() {
        assertThrows(IllegalStateException.class, () -> new TmdbClient(http, null));
        assertThrows(IllegalStateException.class, () -> new TmdbClient(http, "  "));
        assertThrows(IllegalStateException.class, () -> TmdbClient.fromEnvironment(name -> null, http));
        assertThrows(IllegalStateException.class, () -> TmdbClient.fromEnvironment(name -> "", http));
    }

    @Test
    void fromEnvironmentReadsTmdbApiKeyVariable() throws Exception {
        TmdbClient c = TmdbClient.fromEnvironment(
                name -> name.equals("TMDB_API_KEY") ? "env-key" : null, http);
        http.respond(200, fixture("popular.json"));
        c.fetchPopularMovies(1);
        assertTrue(http.lastUri().toString().contains("api_key=env-key"));
    }
}
