package com.cameo.server.api;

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
import com.cameo.common.model.Player;
import com.cameo.common.protocol.ServerMessage;
import com.cameo.common.protocol.ServerMessageType;
import com.cameo.server.factory.CinephileModeFactory;
import com.cameo.server.factory.HintProvider;
import com.cameo.server.factory.ImpostorModeFactory;
import com.cameo.server.factory.MatchModeFactory;
import com.cameo.server.mediator.GameRoomMediator;
import com.cameo.server.service.RoomManager;
import com.cameo.server.service.RoomNotFoundException;
import com.cameo.server.tmdb.MovieRepository;
import com.cameo.server.tmdb.TmdbApiException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * API REST/JSON sobre el {@link HttpServer} nativo de Java.
 *
 * <p>Privacidad: el {@code playerId} es el secreto de cada cliente (da acceso a su buzón, donde
 * llega su rol de Impostor). Por eso la API nunca devuelve {@code playerId}s: solo nicknames.
 */
public class CameoHttpServer {
    private static final System.Logger LOG = System.getLogger(CameoHttpServer.class.getName());
    private static final int MAX_BODY_BYTES = 64 * 1024;
    private static final int MAX_CLUE_CHARS = 280;
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private final RoomManager rooms;
    private final MovieRepository movies;
    private final HttpServer server;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    /** "CODE/playerId" → buzón. */
    private final Map<String, PlayerMailbox> mailboxes = new ConcurrentHashMap<>();

    /** Escucha solo en loopback (puerto 0 = aleatorio). */
    public CameoHttpServer(RoomManager rooms, MovieRepository movies, int port) throws IOException {
        this(rooms, movies, new InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), port));
    }

    public CameoHttpServer(RoomManager rooms, MovieRepository movies, InetSocketAddress address)
            throws IOException {
        this.rooms = rooms;
        this.movies = movies;
        this.server = HttpServer.create(address, 0);
        this.server.createContext("/", this::handle);
        this.server.setExecutor(executor);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
        executor.shutdownNow();
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    // ---------- Enrutado y errores ----------

    private void handle(HttpExchange ex) throws IOException {
        int status;
        Object body;
        try {
            Object[] result = route(ex);
            status = (Integer) result[0];
            body = result[1];
        } catch (ApiException e) {
            status = e.status();
            body = new ErrorResponse(e.getMessage());
        } catch (RoomNotFoundException e) {
            status = 404;
            body = new ErrorResponse(e.getMessage());
        } catch (TmdbApiException e) {
            LOG.log(System.Logger.Level.WARNING, "Fallo de TMDB: {0}", e.getMessage());
            status = 502;
            body = new ErrorResponse("Error al consultar TMDB");
        } catch (JsonProcessingException e) {
            status = 400;
            body = new ErrorResponse("JSON inválido");
        } catch (IllegalArgumentException | IllegalStateException e) {
            status = 400;
            body = new ErrorResponse(e.getMessage());
        } catch (Exception e) {
            LOG.log(System.Logger.Level.ERROR, "Error interno", e);
            status = 500;
            body = new ErrorResponse("Error interno");
        }
        send(ex, status, body);
    }

    private static void send(HttpExchange ex, int status, Object body) throws IOException {
        byte[] bytes = MAPPER.writeValueAsBytes(body);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (var out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    private Object[] route(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        String[] seg = path.split("/");  // ["", "api", "rooms", code, action]
        String method = ex.getRequestMethod();

        if (seg.length >= 3 && seg[1].equals("api")) {
            if (seg[2].equals("rooms")) {
                if (seg.length == 3) {
                    requireMethod(ex, "POST");
                    return createRoom(ex);
                }
                if (seg.length == 5) {
                    String code = seg[3].toUpperCase();
                    switch (seg[4]) {
                        case "join" -> { requireMethod(ex, "POST"); return join(ex, code); }
                        case "leave" -> { requireMethod(ex, "POST"); return leave(ex, code); }
                        case "vote" -> { requireMethod(ex, "POST"); return vote(ex, code); }
                        case "clue" -> { requireMethod(ex, "POST"); return clue(ex, code); }
                        case "start" -> { requireMethod(ex, "POST"); return start(ex, code); }
                        case "messages" -> { requireMethod(ex, "GET"); return messages(ex, code); }
                        default -> { }
                    }
                }
            } else if (seg[2].equals("movies") && seg.length == 4) {
                if (seg[3].equals("popular")) { requireMethod(ex, "GET"); return popular(ex); }
                if (seg[3].equals("search")) { requireMethod(ex, "GET"); return search(ex); }
            }
        }
        throw new ApiException(404, "Ruta no encontrada: " + method + " " + path);
    }

    private static void requireMethod(HttpExchange ex, String expected) {
        if (!ex.getRequestMethod().equals(expected)) {
            ex.getResponseHeaders().set("Allow", expected);
            throw new ApiException(405, "Método no permitido; use " + expected);
        }
    }

    // ---------- Endpoints de salas ----------

    private Object[] createRoom(HttpExchange ex) throws IOException {
        CreateRoomRequest req = readBody(ex, CreateRoomRequest.class);
        if (req.mode() == null) {
            throw new ApiException(400, "Falta el campo 'mode'");
        }
        return ok(new CreateRoomResponse(rooms.createRoom(req.mode())));
    }

    private Object[] join(HttpExchange ex, String code) throws IOException {
        rooms.getRoom(code); // 404 antes que validar el cuerpo
        JoinRoomRequest req = readBody(ex, JoinRoomRequest.class);
        requireText(req.playerId(), "playerId");
        requireText(req.nickname(), "nickname");

        GameRoomMediator mediator = rooms.joinRoom(code, new Player(req.playerId(), req.nickname()));
        PlayerMailbox mailbox = new PlayerMailbox();
        mailboxes.put(mailboxKey(code, req.playerId()), mailbox);
        mediator.registerListener(req.playerId(), mailbox);
        return ok(publicView(code));
    }

    private Object[] leave(HttpExchange ex, String code) throws IOException {
        GameRoomMediator mediator = rooms.getMediator(code);
        LeaveRoomRequest req = readBody(ex, LeaveRoomRequest.class);
        requireText(req.playerId(), "playerId");
        requireMember(mediator, req.playerId());

        rooms.leaveRoom(code, req.playerId());
        mailboxes.remove(mailboxKey(code, req.playerId()));
        return ok(Map.of("left", true));
    }

    private Object[] vote(HttpExchange ex, String code) throws IOException {
        GameRoomMediator mediator = rooms.getMediator(code);
        VoteRequest req = readBody(ex, VoteRequest.class);
        requireText(req.playerId(), "playerId");
        if (req.movieId() == null) throw new ApiException(400, "Falta el campo 'movieId'");
        if (req.voteType() == null) throw new ApiException(400, "Falta el campo 'voteType'");
        requireMember(mediator, req.playerId());

        boolean match = mediator.submitVote(req.playerId(), req.movieId(), req.voteType());
        return ok(new VoteResponse(match, match ? req.movieId() : null));
    }

    private Object[] clue(HttpExchange ex, String code) throws IOException {
        GameRoomMediator mediator = rooms.getMediator(code);
        ClueRequest req = readBody(ex, ClueRequest.class);
        requireText(req.playerId(), "playerId");
        requireText(req.text(), "text");
        if (req.text().length() > MAX_CLUE_CHARS) {
            throw new ApiException(400, "La pista supera los " + MAX_CLUE_CHARS + " caracteres");
        }
        requireMember(mediator, req.playerId());
        mediator.broadcastClue(req.playerId(), req.text().strip());
        return ok(Map.of("sent", true));
    }

    private Object[] start(HttpExchange ex, String code) throws IOException {
        GameRoomMediator mediator = rooms.getMediator(code);
        StartRoundRequest req = readBody(ex, StartRoundRequest.class);
        requireText(req.playerId(), "playerId");
        requireMember(mediator, req.playerId());
        GameModeType mode = rooms.getRoom(code).mode();

        return switch (mode) {
            case MATCH -> {
                var filter = MatchModeFactory.buildFilter(req.genre(), req.minRating(), req.maxDurationMinutes());
                List<Movie> candidates = new MatchModeFactory(movies, filter).createRoundGenerator().candidates();
                yield ok(new StartRoundResponse(mode, candidates, null, null, null, null, null, null));
            }
            case CINEPHILE -> {
                var factory = new CinephileModeFactory(movies);
                Movie movie = factory.createRoundGenerator().nextMovie();
                HintProvider hints = factory.createHintProvider();
                // Nunca se envía el título: solo la pista de nivel 1.
                yield ok(new StartRoundResponse(mode, null, null, null, null,
                        hints.hintFor(movie, 1), 1, hints.maxLevel()));
            }
            case IMPOSTOR -> {
                var factory = new ImpostorModeFactory(movies);
                Movie movie = factory.createRoundGenerator().nextMovie();
                String hint = factory.createHintProvider().hintFor(movie);
                PlayerMailbox mine = mailboxes.get(mailboxKey(code, req.playerId()));
                ServerMessage role;
                synchronized (mediator) { // reparto + recogida atómicos respecto a otro /start
                    mediator.assignRoles(movie, hint);
                    role = mine.takeFirst(ServerMessageType.ROLE_ASSIGNED)
                            .orElseThrow(() -> new IllegalStateException("No se pudo asignar el rol"));
                }
                yield ok(roleResponse(role));
            }
        };
    }

    private Object[] messages(HttpExchange ex, String code) {
        GameRoomMediator mediator = rooms.getMediator(code);
        String playerId = queryParams(ex).get("playerId");
        requireText(playerId, "playerId");
        requireMember(mediator, playerId);
        PlayerMailbox mailbox = mailboxes.get(mailboxKey(code, playerId));
        return ok(mailbox == null ? List.of() : mailbox.drain());
    }

    // ---------- Endpoints de películas ----------

    private Object[] popular(HttpExchange ex) {
        String raw = queryParams(ex).getOrDefault("page", "1");
        int page;
        try {
            page = Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw new ApiException(400, "Parámetro 'page' inválido");
        }
        if (page < 1) throw new ApiException(400, "Parámetro 'page' inválido");
        return ok(movies.fetchPopularMovies(page));
    }

    private Object[] search(HttpExchange ex) {
        String q = queryParams(ex).get("q");
        if (q == null || q.isBlank()) throw new ApiException(400, "Falta el parámetro 'q'");
        return ok(movies.searchMovies(q));
    }

    // ---------- Utilidades ----------

    private static Object[] ok(Object body) {
        return new Object[] {200, body};
    }

    private RoomResponse publicView(String code) {
        var room = rooms.getRoom(code);
        return new RoomResponse(code, room.mode(), room.players().stream().map(Player::nickname).toList());
    }

    private static StartRoundResponse roleResponse(ServerMessage role) {
        Map<String, Object> p = role.payload();
        Number movieId = (Number) p.get("movieId");
        return new StartRoundResponse(GameModeType.IMPOSTOR, null, (String) p.get("role"),
                movieId == null ? null : movieId.longValue(), (String) p.get("title"),
                (String) p.get("hint"), null, null);
    }

    private static String mailboxKey(String code, String playerId) {
        return code + "/" + playerId;
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new ApiException(400, "Falta el campo '" + field + "'");
        }
    }

    private static void requireMember(GameRoomMediator mediator, String playerId) {
        if (mediator.getPlayers().stream().noneMatch(p -> p.id().equals(playerId))) {
            throw new ApiException(400, "El jugador no está en la sala");
        }
    }

    private static <T> T readBody(HttpExchange ex, Class<T> type) throws IOException {
        byte[] bytes = ex.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
        if (bytes.length > MAX_BODY_BYTES) {
            throw new ApiException(400, "Cuerpo demasiado grande");
        }
        T value = MAPPER.readValue(bytes, type);
        if (value == null) {
            throw new ApiException(400, "Cuerpo vacío");
        }
        return value;
    }

    private static Map<String, String> queryParams(HttpExchange ex) {
        Map<String, String> params = new HashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw == null || raw.isEmpty()) return params;
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            String k = eq < 0 ? pair : pair.substring(0, eq);
            String v = eq < 0 ? "" : pair.substring(eq + 1);
            params.put(URLDecoder.decode(k, StandardCharsets.UTF_8), URLDecoder.decode(v, StandardCharsets.UTF_8));
        }
        return params;
    }
}
