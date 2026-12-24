package com.cameo.client.net;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.dto.RoomResponse;
import com.cameo.common.dto.StartRoundRequest;
import com.cameo.common.dto.StartRoundResponse;
import com.cameo.common.dto.VoteResponse;
import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Movie;
import com.cameo.common.model.VoteType;
import com.cameo.common.protocol.ServerMessage;
import com.cameo.common.protocol.ServerMessageType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CameoApiClientTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private FakeServer server;
    private CameoApiClient client;

    @BeforeEach
    void setUp() throws Exception {
        server = new FakeServer();
        client = new CameoApiClient(server.url());
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    private JsonNode lastBody() throws Exception {
        return JSON.readTree(server.last().body());
    }

    // ---------- endpoints ----------
    @Test
    void createRoomPostsModeAndReturnsCode() throws Exception {
        server.on("POST", "/api/rooms", 200, "{\"code\":\"AB12\"}");
        assertEquals("AB12", client.createRoom(GameModeType.CINEPHILE));
        assertEquals("POST", server.last().method());
        assertEquals("CINEPHILE", lastBody().get("mode").asText());
    }

    @Test
    void joinRoomSendsPlayerIdAndNicknameAndParsesRoom() throws Exception {
        server.on("POST", "/api/rooms/AB12/join", 200,
                "{\"code\":\"AB12\",\"mode\":\"MATCH\",\"players\":[\"Ana\",\"Leo\"]}");
        RoomResponse room = client.joinRoom("AB12", "Leo");
        assertEquals(new RoomResponse("AB12", GameModeType.MATCH, List.of("Ana", "Leo")), room);
        assertEquals("Leo", lastBody().get("nickname").asText());
        assertFalse(lastBody().get("playerId").asText().isBlank());
    }

    @Test
    void submitVoteSendsFieldsAndParsesResponse() throws Exception {
        server.on("POST", "/api/rooms/AB12/vote", 200, "{\"matchFound\":true,\"movieId\":603}");
        VoteResponse r = client.submitVote("AB12", 603, VoteType.YES);
        assertTrue(r.matchFound());
        assertEquals(603L, r.movieId());
        assertEquals(603, lastBody().get("movieId").asLong());
        assertEquals("YES", lastBody().get("voteType").asText());
        assertTrue(lastBody().has("playerId"));
    }

    @Test
    void voteResponseWithoutMovieIdParses() {
        server.on("POST", "/api/rooms/AB12/vote", 200, "{\"matchFound\":false}");
        VoteResponse r = client.submitVote("AB12", 1, VoteType.NO);
        assertFalse(r.matchFound());
        assertNull(r.movieId());
    }

    @Test
    void startRoundSendsFiltersAndOverridesForeignPlayerId() throws Exception {
        server.on("POST", "/api/rooms/AB12/start", 200,
                "{\"mode\":\"MATCH\",\"candidates\":[{\"id\":1,\"title\":\"Matrix\",\"genres\":[\"Acción\"],"
                        + "\"rating\":8.2,\"runtimeMinutes\":0,\"overview\":\"x\",\"releaseYear\":1999}]}");
        StartRoundResponse r = client.startRound("AB12", new StartRoundRequest("otro-jugador", "Acción", 7.5, null));
        assertEquals("Matrix", r.candidates().get(0).title());
        assertEquals(1999, r.candidates().get(0).releaseYear());
        assertEquals("Acción", lastBody().get("genre").asText());
        assertEquals(7.5, lastBody().get("minRating").asDouble());
        assertNotEquals("otro-jugador", lastBody().get("playerId").asText());
    }

    @Test
    void startRoundAcceptsNullFilters() throws Exception {
        server.on("POST", "/api/rooms/AB12/start", 200,
                "{\"mode\":\"CINEPHILE\",\"hint\":\"Una pista\",\"hintLevel\":1,\"maxLevel\":3}");
        StartRoundResponse r = client.startRound("AB12", null);
        assertEquals("Una pista", r.hint());
        assertEquals(3, r.maxLevel());
        assertTrue(lastBody().has("playerId"));
    }

    @Test
    void leaveAndClueSendPlayerId() throws Exception {
        server.on("POST", "/api/rooms/AB12/leave", 200, "{\"left\":true}");
        server.on("POST", "/api/rooms/AB12/clue", 200, "{\"sent\":true}");
        client.leaveRoom("AB12");
        assertTrue(lastBody().has("playerId"));
        client.sendClue("AB12", "Hay una nave");
        assertEquals("Hay una nave", lastBody().get("text").asText());
        assertTrue(lastBody().has("playerId"));
    }

    @Test
    void pollMessagesUsesGetWithPlayerIdInQueryAndParsesMessages() {
        server.on("GET", "/api/rooms/AB12/messages", 200,
                "[{\"type\":\"PLAYER_JOINED\",\"payload\":{\"nickname\":\"Ana\"}},"
                        + "{\"type\":\"MATCH_FOUND\",\"payload\":{\"movieId\":603}}]");
        List<ServerMessage> msgs = client.pollMessages("AB12");
        assertEquals(2, msgs.size());
        assertEquals(ServerMessageType.PLAYER_JOINED, msgs.get(0).type());
        assertEquals("Ana", msgs.get(0).payload().get("nickname"));
        assertEquals(603, ((Number) msgs.get(1).payload().get("movieId")).intValue());
        assertEquals("GET", server.last().method());
        assertTrue(server.last().query().startsWith("playerId="));
        assertDoesNotThrow(() -> UUID.fromString(server.last().query().substring("playerId=".length())));
    }

    @Test
    void moviesEndpointsParseMovies() {
        server.on("GET", "/api/movies/popular", 200,
                "[{\"id\":1,\"title\":\"Matrix\",\"genres\":[],\"rating\":8.0,\"runtimeMinutes\":0,"
                        + "\"overview\":\"x\",\"releaseYear\":0}]");
        server.on("GET", "/api/movies/search", 200, "[]");
        List<Movie> popular = client.getPopularMovies(2);
        assertEquals("Matrix", popular.get(0).title());
        assertEquals("page=2", server.last().query());
        assertTrue(client.searchMovies("el señor & los anillos").isEmpty());
        assertEquals("q=el+se%C3%B1or+%26+los+anillos", server.last().query());
    }

    @Test
    void roomCodeIsEncodedAsASinglePathSegment() {
        assertThrows(ApiClientException.class, () -> client.joinRoom("a b/../x", "n")); // 404 del servidor falso
        assertEquals("/api/rooms/a%20b%2F..%2Fx/join", server.last().path());
    }

    // ---------- playerId ----------
    @Test
    void playerIdIsValidUuidStablePerClientAndDifferentAcrossClients() throws Exception {
        server.on("POST", "/api/rooms/AB12/join", 200, "{\"code\":\"AB12\",\"mode\":\"MATCH\",\"players\":[]}");
        server.on("POST", "/api/rooms/AB12/leave", 200, "{}");
        client.joinRoom("AB12", "A");
        String first = lastBody().get("playerId").asText();
        client.leaveRoom("AB12");
        String second = lastBody().get("playerId").asText();
        new CameoApiClient(server.url()).joinRoom("AB12", "B");
        String other = lastBody().get("playerId").asText();

        assertEquals(first, UUID.fromString(first).toString());
        assertEquals(first, second);
        assertNotEquals(first, other);
    }

    @Test
    void playerIdIsNotExposedByTheClientApi() {
        for (Method m : CameoApiClient.class.getMethods()) {
            assertFalse(m.getName().toLowerCase().contains("playerid"), m.getName());
        }
        assertTrue(java.util.Arrays.stream(CameoApiClient.class.getFields()).findAny().isEmpty());
    }

    // ---------- errores ----------
    @Test
    void errorStatusesMapToApiClientExceptionWithServerMessage() {
        server.on("POST", "/api/rooms/ZZZZ/join", 404, "{\"error\":\"La sala no existe: ZZZZ\"}");
        server.on("POST", "/api/rooms/AB12/vote", 400, "{\"error\":\"El jugador no está en la sala\"}");
        server.on("GET", "/api/movies/popular", 502, "{\"error\":\"Error al consultar TMDB\"}");

        ApiClientException notFound = assertThrows(ApiClientException.class, () -> client.joinRoom("ZZZZ", "n"));
        assertEquals(404, notFound.getStatusCode());
        assertEquals("La sala no existe: ZZZZ", notFound.getMessage());

        ApiClientException bad = assertThrows(ApiClientException.class,
                () -> client.submitVote("AB12", 1, VoteType.YES));
        assertEquals(400, bad.getStatusCode());
        assertEquals("El jugador no está en la sala", bad.getMessage());

        ApiClientException gateway = assertThrows(ApiClientException.class, () -> client.getPopularMovies(1));
        assertEquals(502, gateway.getStatusCode());
        assertEquals("Error al consultar TMDB", gateway.getMessage());
    }

    @Test
    void nonJsonErrorBodyGetsGenericMessage() {
        server.on("GET", "/api/movies/popular", 500, "<html>boom</html>");
        ApiClientException e = assertThrows(ApiClientException.class, () -> client.getPopularMovies(1));
        assertEquals(500, e.getStatusCode());
        assertEquals("El servidor respondió con HTTP 500", e.getMessage());
    }

    @Test
    void invalidJsonOn200Throws() {
        server.on("GET", "/api/movies/popular", 200, "{not json");
        ApiClientException e = assertThrows(ApiClientException.class, () -> client.getPopularMovies(1));
        assertEquals("Respuesta del servidor inválida", e.getMessage());
    }

    @Test
    void unreachableServerGivesStatusZeroAndNoSecrets() {
        String url = server.url();
        server.close();
        CameoApiClient lost = new CameoApiClient(url);
        ApiClientException e = assertThrows(ApiClientException.class, () -> lost.pollMessages("AB12"));
        assertEquals(0, e.getStatusCode());
        assertEquals("No se puede conectar con el servidor", e.getMessage());
        assertNull(e.getCause());
        assertFalse(e.getMessage().contains("127.0.0.1"));
    }

    @Test
    void invalidServerUrlIsRejected() {
        for (String bad : new String[] {"", "   ", "localhost:8080", "ftp://x", "http://", "no url", null}) {
            ApiClientException e = assertThrows(ApiClientException.class, () -> new CameoApiClient(bad), String.valueOf(bad));
            assertEquals(0, e.getStatusCode());
        }
    }

    @Test
    void trailingSlashAndWhitespaceInUrlAreTolerated() {
        server.on("GET", "/api/movies/popular", 200, "[]");
        assertTrue(new CameoApiClient("  " + server.url() + "/ ").getPopularMovies(1).isEmpty());
    }
}
