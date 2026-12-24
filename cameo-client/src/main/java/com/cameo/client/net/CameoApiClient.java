package com.cameo.client.net;

import com.cameo.common.dto.ClueRequest;
import com.cameo.common.dto.CreateRoomRequest;
import com.cameo.common.dto.CreateRoomResponse;
import com.cameo.common.dto.ErrorResponse;
import com.cameo.common.dto.JoinRoomRequest;
import com.cameo.common.dto.LeaveRoomRequest;
import com.cameo.common.dto.RoomResponse;
import com.cameo.common.dto.StartRoundRequest;
import com.cameo.common.dto.StartRoundResponse;
import com.cameo.common.dto.VoteRequest;
import com.cameo.common.dto.VoteResponse;
import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Movie;
import com.cameo.common.model.VoteType;
import com.cameo.common.protocol.ServerMessage;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Cliente HTTP del servidor CAMEO. Solo transporta datos: no contiene reglas de juego.
 *
 * <p>Cada instancia genera un {@code playerId} secreto (UUID) que solo se envía al servidor; no
 * hay forma de leerlo desde fuera ni aparece en los mensajes de error. Los métodos bloquean:
 * no deben llamarse desde el hilo de JavaFX.
 */
public class CameoApiClient {
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private final HttpClient http;
    private final String baseUrl;
    private final String playerId = UUID.randomUUID().toString();

    public CameoApiClient(String baseUrl) {
        this(HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build(), baseUrl);
    }

    public CameoApiClient(HttpClient http, String baseUrl) {
        this.http = http;
        this.baseUrl = normalize(baseUrl);
    }

    // ---------- Salas ----------

    public String createRoom(GameModeType mode) {
        return post("/api/rooms", new CreateRoomRequest(mode), CreateRoomResponse.class).code();
    }

    public RoomResponse joinRoom(String code, String nickname) {
        return post(roomPath(code, "join"), new JoinRoomRequest(playerId, nickname), RoomResponse.class);
    }

    public void leaveRoom(String code) {
        post(roomPath(code, "leave"), new LeaveRoomRequest(playerId), Object.class);
    }

    /** El {@code playerId} de {@code filters} se ignora y se sustituye por el de este cliente. */
    public StartRoundResponse startRound(String code, StartRoundRequest filters) {
        StartRoundRequest f = filters == null ? new StartRoundRequest(null, null, null, null) : filters;
        StartRoundRequest req = new StartRoundRequest(playerId, f.genre(), f.minRating(), f.maxDurationMinutes());
        return post(roomPath(code, "start"), req, StartRoundResponse.class);
    }

    public VoteResponse submitVote(String code, long movieId, VoteType voteType) {
        return post(roomPath(code, "vote"), new VoteRequest(playerId, movieId, voteType), VoteResponse.class);
    }

    public void sendClue(String code, String text) {
        post(roomPath(code, "clue"), new ClueRequest(playerId, text), Object.class);
    }

    /** Recoge (y vacía) los mensajes pendientes de este jugador. */
    public List<ServerMessage> pollMessages(String code) {
        return get(roomPath(code, "messages") + "?playerId=" + encode(playerId),
                MAPPER.getTypeFactory().constructCollectionType(List.class, ServerMessage.class));
    }

    // ---------- Películas ----------

    public List<Movie> getPopularMovies(int page) {
        return get("/api/movies/popular?page=" + page,
                MAPPER.getTypeFactory().constructCollectionType(List.class, Movie.class));
    }

    public List<Movie> searchMovies(String query) {
        return get("/api/movies/search?q=" + encode(query),
                MAPPER.getTypeFactory().constructCollectionType(List.class, Movie.class));
    }

    // ---------- Transporte ----------

    private <T> T post(String path, Object body, Class<T> type) {
        String json;
        try {
            json = MAPPER.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            throw new ApiClientException(0, "No se pudo preparar la petición");
        }
        HttpRequest request = newRequest(path)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8)).build();
        return exchange(request, MAPPER.constructType(type));
    }

    private <T> T get(String pathAndQuery, JavaType type) {
        return exchange(newRequest(pathAndQuery).GET().build(), type);
    }

    private HttpRequest.Builder newRequest(String pathAndQuery) {
        return HttpRequest.newBuilder(URI.create(baseUrl + pathAndQuery))
                .timeout(REQUEST_TIMEOUT).header("Accept", "application/json");
    }

    private <T> T exchange(HttpRequest request, JavaType type) {
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiClientException(0, "Operación interrumpida");
        } catch (IOException e) {
            // Sin causa ni URL en el mensaje: la query de /messages lleva el playerId.
            throw new ApiClientException(0, "No se puede conectar con el servidor");
        }
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            throw new ApiClientException(status, errorMessage(response.body(), status));
        }
        try {
            return MAPPER.readValue(response.body(), type);
        } catch (JsonProcessingException e) {
            throw new ApiClientException(status, "Respuesta del servidor inválida");
        }
    }

    private static String errorMessage(String body, int status) {
        try {
            ErrorResponse err = MAPPER.readValue(body, ErrorResponse.class);
            if (err != null && err.error() != null && !err.error().isBlank()) {
                return err.error();
            }
        } catch (IOException ignored) {
            // cuerpo que no es JSON (p. ej. HTML de un proxy): mensaje genérico
        }
        return "El servidor respondió con HTTP " + status;
    }

    // ---------- Utilidades ----------

    private static String normalize(String url) {
        String trimmed = url == null ? "" : url.strip();
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException e) {
            throw invalidUrl();
        }
        String scheme = uri.getScheme();
        if (uri.getHost() == null || scheme == null
                || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw invalidUrl();
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    private static ApiClientException invalidUrl() {
        return new ApiClientException(0, "URL del servidor inválida (ejemplo: http://127.0.0.1:8080)");
    }

    private static String roomPath(String code, String action) {
        String safe = URLEncoder.encode(code == null ? "" : code.strip(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        return "/api/rooms/" + safe + "/" + action;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
