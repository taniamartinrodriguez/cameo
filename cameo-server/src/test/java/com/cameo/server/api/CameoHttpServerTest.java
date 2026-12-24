package com.cameo.server.api;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.model.Movie;
import com.cameo.server.service.RoomManager;
import com.cameo.server.support.StubMovieRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CameoHttpServerTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    private final Movie matrix = new Movie(1, "Matrix", List.of("Acción"), 8.2, 0,
            "En 1999 Matrix revela a Neo que el mundo es una simulacion creada por las maquinas.", 1999);
    private final Movie heat = new Movie(2, "Heat", List.of("Crimen"), 6.5, 0, "Un robo en Los Angeles.", 1995);
    private final Movie ida = new Movie(3, "Ida", List.of("Drama"), 7.5, 0, "Una novicia en 1962.", 2013);

    private StubMovieRepository repo;
    private CameoHttpServer server;
    private final HttpClient http = HttpClient.newHttpClient();
    private String base;

    @BeforeEach
    void setUp() throws Exception {
        repo = new StubMovieRepository().withPopular(1, matrix, heat, ida).withPopular(2, ida);
        server = new CameoHttpServer(new RoomManager(), repo, 0);
        server.start();
        base = "http://127.0.0.1:" + server.getPort();
    }

    @AfterEach
    void tearDown() {
        server.stop();
    }

    // ---------- helpers ----------
    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path));
        if (body == null) b.method(method, HttpRequest.BodyPublishers.noBody());
        else b.method(method, HttpRequest.BodyPublishers.ofString(body))
                .header("Content-Type", "application/json");
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String body) throws Exception { return send("POST", path, body); }
    private HttpResponse<String> get(String path) throws Exception { return send("GET", path, null); }

    private String createRoom(String mode) throws Exception {
        HttpResponse<String> r = post("/api/rooms", "{\"mode\":\"" + mode + "\"}");
        assertEquals(200, r.statusCode());
        return JSON.readTree(r.body()).get("code").asText();
    }

    private HttpResponse<String> join(String code, String id, String nick) throws Exception {
        return post("/api/rooms/" + code + "/join", "{\"playerId\":\"" + id + "\",\"nickname\":\"" + nick + "\"}");
    }

    private JsonNode messages(String code, String id) throws Exception {
        HttpResponse<String> r = get("/api/rooms/" + code + "/messages?playerId=" + id);
        assertEquals(200, r.statusCode());
        return JSON.readTree(r.body());
    }

    private static String vote(String id, long movie, String type) {
        return "{\"playerId\":\"" + id + "\",\"movieId\":" + movie + ",\"voteType\":\"" + type + "\"}";
    }

    // ---------- flujo MATCH ----------
    @Test
    void fullMatchFlowCreateJoinTwoVoteYesGetMatchFound() throws Exception {
        String code = createRoom("MATCH");
        assertTrue(code.matches("[A-Z0-9]{4}"));
        assertEquals(200, join(code, "id-ana", "Ana").statusCode());
        assertEquals(200, join(code, "id-leo", "Leo").statusCode());

        JsonNode first = JSON.readTree(post("/api/rooms/" + code + "/vote", vote("id-ana", 1, "YES")).body());
        assertFalse(first.get("matchFound").asBoolean());
        assertFalse(first.has("movieId"));

        JsonNode second = JSON.readTree(post("/api/rooms/" + code + "/vote", vote("id-leo", 1, "YES")).body());
        assertTrue(second.get("matchFound").asBoolean());
        assertEquals(1, second.get("movieId").asLong());

        // El otro jugador se entera por su buzón (MATCH_FOUND) y el buzón se vacía al leerlo.
        JsonNode ana = messages(code, "id-ana");
        boolean found = false;
        for (JsonNode m : ana) found |= m.get("type").asText().equals("MATCH_FOUND");
        assertTrue(found);
        assertEquals(0, messages(code, "id-ana").size());
    }

    @Test
    void individualVotesNeverReachOtherPlayers() throws Exception {
        String code = createRoom("MATCH");
        join(code, "id-ana", "Ana");
        join(code, "id-leo", "Leo");
        post("/api/rooms/" + code + "/vote", vote("id-ana", 1, "NO"));
        post("/api/rooms/" + code + "/vote", vote("id-leo", 1, "YES"));
        String leoInbox = messages(code, "id-leo").toString();
        String anaInbox = messages(code, "id-ana").toString();
        assertFalse(leoInbox.contains("VOTE") || leoInbox.contains("\"NO\"") || leoInbox.contains("MATCH_FOUND"));
        assertFalse(anaInbox.contains("MATCH_FOUND"));
    }

    @Test
    void apiNeverExposesPlayerIds() throws Exception {
        String code = createRoom("MATCH");
        String joinAna = join(code, "secret-ana", "Ana").body();
        String joinLeo = join(code, "secret-leo", "Leo").body();
        assertFalse(joinAna.contains("secret-") || joinLeo.contains("secret-"));
        assertTrue(joinLeo.contains("Ana") && joinLeo.contains("Leo"));
        assertFalse(messages(code, "secret-ana").toString().contains("secret-"));
    }

    @Test
    void matchStartReturnsFilteredCandidates() throws Exception {
        String code = createRoom("MATCH");
        join(code, "p1", "Ana");
        JsonNode all = JSON.readTree(post("/api/rooms/" + code + "/start", "{\"playerId\":\"p1\"}").body());
        assertEquals(3, all.get("candidates").size());

        JsonNode filtered = JSON.readTree(post("/api/rooms/" + code + "/start",
                "{\"playerId\":\"p1\",\"minRating\":7.0,\"genre\":\"drama\"}").body());
        assertEquals(1, filtered.get("candidates").size());
        assertEquals("Ida", filtered.get("candidates").get(0).get("title").asText());
    }

    // ---------- 404 / 400 / 405 ----------
    @Test
    void unknownRoomReturns404OnEveryRoomEndpoint() throws Exception {
        assertEquals(404, join("ZZZZ", "p", "n").statusCode());
        assertEquals(404, post("/api/rooms/ZZZZ/leave", "{\"playerId\":\"p\"}").statusCode());
        assertEquals(404, post("/api/rooms/ZZZZ/vote", vote("p", 1, "YES")).statusCode());
        assertEquals(404, post("/api/rooms/ZZZZ/start", "{\"playerId\":\"p\"}").statusCode());
        assertEquals(404, get("/api/rooms/ZZZZ/messages?playerId=p").statusCode());
    }

    @Test
    void unknownRouteIs404AndWrongMethodIs405() throws Exception {
        assertEquals(404, get("/nope").statusCode());
        assertEquals(404, post("/api/rooms/ABCD/unknown", "{}").statusCode());
        HttpResponse<String> r = get("/api/rooms");
        assertEquals(405, r.statusCode());
        assertEquals("POST", r.headers().firstValue("Allow").orElseThrow());
        assertEquals(405, post("/api/movies/popular", "{}").statusCode());
    }

    @Test
    void badRequestsReturn400() throws Exception {
        assertEquals(400, post("/api/rooms", "{not json").statusCode());
        assertEquals(400, post("/api/rooms", "").statusCode());
        assertEquals(400, post("/api/rooms", "{}").statusCode());
        assertEquals(400, post("/api/rooms", "{\"mode\":\"CHESS\"}").statusCode());

        String code = createRoom("MATCH");
        assertEquals(400, post("/api/rooms/" + code + "/join", "{\"playerId\":\"p\"}").statusCode());
        join(code, "p1", "Ana");
        assertEquals(400, join(code, "p1", "Otra").statusCode());               // jugador repetido
        assertEquals(400, post("/api/rooms/" + code + "/vote", vote("p1", 1, "MAYBE_NOT")).statusCode());
        assertEquals(400, post("/api/rooms/" + code + "/vote", "{\"playerId\":\"p1\",\"voteType\":\"YES\"}").statusCode());
        assertEquals(400, post("/api/rooms/" + code + "/vote", vote("ghost", 1, "YES")).statusCode());
        assertEquals(400, post("/api/rooms/" + code + "/leave", "{\"playerId\":\"ghost\"}").statusCode());
        assertEquals(400, get("/api/rooms/" + code + "/messages").statusCode());
        assertEquals(400, get("/api/rooms/" + code + "/messages?playerId=ghost").statusCode());
        assertEquals(400, post("/api/rooms/" + code + "/start", "{\"playerId\":\"ghost\"}").statusCode());
    }

    @Test
    void oversizedBodyIs400() throws Exception {
        String big = "{\"mode\":\"MATCH\",\"x\":\"" + "a".repeat(70_000) + "\"}";
        assertEquals(400, post("/api/rooms", big).statusCode());
    }

    @Test
    void votingInNonMatchRoomIs400() throws Exception {
        String code = createRoom("IMPOSTOR");
        join(code, "p1", "Ana");
        assertEquals(400, post("/api/rooms/" + code + "/vote", vote("p1", 1, "YES")).statusCode());
    }

    @Test
    void lastPlayerLeavingRemovesRoom() throws Exception {
        String code = createRoom("MATCH");
        join(code, "p1", "Ana");
        assertEquals(200, post("/api/rooms/" + code + "/leave", "{\"playerId\":\"p1\"}").statusCode());
        assertEquals(404, join(code, "p2", "Leo").statusCode());
    }

    // ---------- pistas y salidas ----------
    private static String clueBody(String id, String text) {
        return "{\"playerId\":\"" + id + "\",\"text\":\"" + text + "\"}";
    }

    @Test
    void clueReachesEveryPlayerWithNicknameButNoIds() throws Exception {
        String code = createRoom("IMPOSTOR");
        join(code, "secret-a", "Ana");
        join(code, "secret-b", "Leo");
        HttpResponse<String> r = post("/api/rooms/" + code + "/clue", clueBody("secret-a", "Sale una nave"));
        assertEquals(200, r.statusCode());
        for (String id : new String[] {"secret-a", "secret-b"}) {
            String inbox = messages(code, id).toString();
            assertTrue(inbox.contains("CLUE") && inbox.contains("Sale una nave") && inbox.contains("Ana"), inbox);
            assertFalse(inbox.contains("secret-"));
        }
    }

    @Test
    void clueValidation() throws Exception {
        String code = createRoom("IMPOSTOR");
        join(code, "p1", "Ana");
        assertEquals(404, post("/api/rooms/ZZZZ/clue", clueBody("p1", "x")).statusCode());
        assertEquals(400, post("/api/rooms/" + code + "/clue", clueBody("p1", "  ")).statusCode());
        assertEquals(400, post("/api/rooms/" + code + "/clue", "{\"playerId\":\"p1\"}").statusCode());
        assertEquals(400, post("/api/rooms/" + code + "/clue", clueBody("ghost", "hola")).statusCode());
        assertEquals(400, post("/api/rooms/" + code + "/clue", clueBody("p1", "a".repeat(281))).statusCode());
        assertEquals(200, post("/api/rooms/" + code + "/clue", clueBody("p1", "a".repeat(280))).statusCode());
        assertEquals(405, get("/api/rooms/" + code + "/clue").statusCode());
    }

    @Test
    void leavingNotifiesOthersWithPlayerLeftWithoutIds() throws Exception {
        String code = createRoom("MATCH");
        join(code, "secret-a", "Ana");
        join(code, "secret-b", "Leo");
        post("/api/rooms/" + code + "/leave", "{\"playerId\":\"secret-b\"}");
        String inbox = messages(code, "secret-a").toString();
        assertTrue(inbox.contains("PLAYER_LEFT") && inbox.contains("Leo"), inbox);
        assertFalse(inbox.contains("secret-"));
    }

    // ---------- películas ----------
    @Test
    void popularReturnsValidMovieJson() throws Exception {
        HttpResponse<String> r = get("/api/movies/popular?page=1");
        assertEquals(200, r.statusCode());
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
        List<Movie> movies = JSON.readValue(r.body(), JSON.getTypeFactory().constructCollectionType(List.class, Movie.class));
        assertEquals(List.of(matrix, heat, ida), movies);
    }

    @Test
    void popularUsesPageParameterAndDefaultsToOne() throws Exception {
        assertEquals(1, JSON.readTree(get("/api/movies/popular?page=2").body()).size());
        assertEquals(3, JSON.readTree(get("/api/movies/popular").body()).size());
        assertEquals(400, get("/api/movies/popular?page=abc").statusCode());
        assertEquals(400, get("/api/movies/popular?page=0").statusCode());
    }

    @Test
    void searchWorksAndRequiresQuery() throws Exception {
        JsonNode found = JSON.readTree(get("/api/movies/search?q=matr").body());
        assertEquals(1, found.size());
        assertEquals("Matrix", found.get(0).get("title").asText());
        assertEquals(400, get("/api/movies/search").statusCode());
        assertEquals(400, get("/api/movies/search?q=%20").statusCode());
    }

    @Test
    void tmdbFailureIs502WithGenericMessage() throws Exception {
        repo.failing = true;
        HttpResponse<String> r = get("/api/movies/popular");
        assertEquals(502, r.statusCode());
        assertEquals("Error al consultar TMDB", JSON.readTree(r.body()).get("error").asText());
        assertFalse(r.body().contains("500"));
        assertEquals(502, get("/api/movies/search?q=x").statusCode());
    }

    // ---------- CINEPHILE ----------
    @Test
    void cinephileStartReturnsLevelOneHintWithoutTitle() throws Exception {
        String code = createRoom("CINEPHILE");
        join(code, "p1", "Ana");
        repo.withPopular(1, matrix);
        HttpResponse<String> r = post("/api/rooms/" + code + "/start", "{\"playerId\":\"p1\"}");
        assertEquals(200, r.statusCode());
        JsonNode n = JSON.readTree(r.body());
        assertEquals(1, n.get("hintLevel").asInt());
        assertEquals(3, n.get("maxLevel").asInt());
        String hint = n.get("hint").asText();
        assertFalse(hint.toLowerCase().contains("matrix"));
        assertFalse(hint.matches(".*\\d.*"));
        assertFalse(n.has("title") || n.has("movieId"));
    }

    // ---------- IMPOSTOR ----------
    @Test
    void impostorStartRevealsOnlyOwnRoleAndNeverLeaksIdentity() throws Exception {
        repo.withPopular(1, matrix);
        String code = createRoom("IMPOSTOR");
        String[] ids = {"secret-a", "secret-b", "secret-c"};
        for (String id : ids) join(code, id, "Nick-" + id.charAt(id.length() - 1));

        JsonNode mine = JSON.readTree(post("/api/rooms/" + code + "/start", "{\"playerId\":\"secret-a\"}").body());
        List<JsonNode> roles = new ArrayList<>(List.of(mine));
        for (String id : new String[] {"secret-b", "secret-c"}) {
            JsonNode inbox = messages(code, id);
            List<JsonNode> mine2 = new ArrayList<>();
            for (JsonNode m : inbox) {
                if (m.get("type").asText().equals("ROLE_ASSIGNED")) mine2.add(m.get("payload"));
            }
            assertEquals(1, mine2.size());
            assertFalse(inbox.toString().contains("secret-")); // nunca ids de nadie
            roles.add(mine2.get(0));
        }
        assertFalse(mine.toString().contains("secret-"));

        long impostors = roles.stream().filter(r -> r.get("role").asText().equals("IMPOSTOR")).count();
        assertEquals(1, impostors);
        for (JsonNode r : roles) {
            if (r.get("role").asText().equals("IMPOSTOR")) {
                assertFalse(r.toString().contains("Matrix"));
                assertFalse(r.has("title") || r.has("movieId"));
                assertTrue(r.get("hint").asText().contains("Acción"));
            } else {
                assertEquals("Matrix", r.get("title").asText());
                assertFalse(r.has("hint"));
            }
        }
        // El caller no tiene su rol duplicado en el buzón.
        assertFalse(messages(code, "secret-a").toString().contains("ROLE_ASSIGNED"));
    }

    @Test
    void impostorStartNeedsTwoPlayers() throws Exception {
        repo.withPopular(1, matrix);
        String code = createRoom("IMPOSTOR");
        join(code, "p1", "Ana");
        assertEquals(400, post("/api/rooms/" + code + "/start", "{\"playerId\":\"p1\"}").statusCode());
    }
}
