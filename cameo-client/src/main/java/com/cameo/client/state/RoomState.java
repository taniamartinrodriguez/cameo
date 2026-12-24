package com.cameo.client.state;

import com.cameo.common.dto.RoomResponse;
import com.cameo.common.dto.StartRoundResponse;
import com.cameo.common.dto.VoteResponse;
import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Movie;
import com.cameo.common.model.PlayerRole;
import com.cameo.common.protocol.ServerMessage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Estado de presentación de la sala que ve ESTE jugador. No decide nada del juego (quién gana,
 * quién es el impostor...): solo refleja lo que el servidor responde o envía. No contiene el
 * {@code playerId}. Se usa solo desde el hilo de JavaFX.
 */
public class RoomState {
    static final int MAX_EVENTS = 200;

    private String code;
    private GameModeType mode;
    private final List<String> nicknames = new ArrayList<>();
    private final List<String> events = new ArrayList<>();
    private Runnable onChange = () -> { };

    // Ronda
    private boolean roundStarted;
    private List<Movie> candidates = List.of();
    private int cardIndex;
    private Long matchedMovieId;
    private Movie matchedMovie;
    private PlayerRole role;
    private Long roleMovieId;
    private String roleMovieTitle;
    private String hint;
    private Integer hintLevel;
    private Integer maxLevel;

    public void setOnChange(Runnable onChange) {
        this.onChange = onChange == null ? () -> { } : onChange;
    }

    // ---------- Entradas ----------

    public void applyJoin(RoomResponse room) {
        code = room.code();
        mode = room.mode();
        nicknames.clear();
        nicknames.addAll(room.players());
        log("Te has unido a la sala " + code);
        changed();
    }

    /** Nueva ronda: descarta lo de la anterior (candidatas, match, rol y pista). */
    public void applyStart(StartRoundResponse r) {
        resetRound();
        roundStarted = true;
        candidates = r.candidates() == null ? List.of() : List.copyOf(r.candidates());
        if (r.role() != null) {
            role = parseRole(r.role());
            roleMovieId = r.movieId();
            roleMovieTitle = r.title();
        }
        hint = r.hint();
        hintLevel = r.hintLevel();
        maxLevel = r.maxLevel();
        log("Ronda iniciada");
        changed();
    }

    public void applyVote(VoteResponse r) {
        if (r.matchFound() && r.movieId() != null) {
            markMatch(r.movieId());
            changed();
        }
    }

    /** Pasa a la siguiente tarjeta (tras votar). */
    public void advance() {
        if (cardIndex < candidates.size()) {
            cardIndex++;
            changed();
        }
    }

    public void applyMessages(List<ServerMessage> messages) {
        boolean any = false;
        for (ServerMessage m : messages) {
            Map<String, Object> p = m.payload();
            switch (m.type()) {
                case PLAYER_JOINED -> {
                    String nick = text(p, "nickname");
                    if (nick != null) {
                        // Se añade siempre: el servidor permite nicknames repetidos.
                        nicknames.add(nick);
                        log(nick + " se ha unido");
                        any = true;
                    }
                }
                case PLAYER_LEFT -> {
                    String nick = text(p, "nickname");
                    if (nick != null) {
                        nicknames.remove(nick); // quita una aparición
                        log(nick + " ha salido");
                        any = true;
                    }
                }
                case ROLE_ASSIGNED -> {
                    PlayerRole assigned = parseRole(text(p, "role"));
                    if (assigned != null) {
                        role = assigned;
                        roleMovieId = number(p, "movieId");
                        roleMovieTitle = text(p, "title");
                        hint = text(p, "hint");
                        log("Se te ha asignado tu rol");
                        any = true;
                    }
                }
                case MATCH_FOUND -> {
                    Long id = number(p, "movieId");
                    if (id != null) {
                        markMatch(id);
                        any = true;
                    }
                }
                case CLUE -> {
                    String text = text(p, "text");
                    if (text != null) {
                        String from = text(p, "from");
                        log((from == null ? "?" : from) + ": " + text);
                        any = true;
                    }
                }
                case ERROR -> {
                    log("Error del servidor");
                    any = true;
                }
                default -> { }
            }
        }
        if (any) {
            changed();
        }
    }

    // ---------- Salidas ----------

    public String code() { return code; }
    public GameModeType mode() { return mode; }
    public List<String> nicknames() { return Collections.unmodifiableList(nicknames); }
    public List<String> eventLog() { return Collections.unmodifiableList(events); }
    public List<Movie> candidates() { return candidates; }
    /** true una vez que este jugador ha iniciado (o recibido) una ronda. */
    public boolean roundStarted() { return roundStarted; }

    /** Tarjeta actual de MATCH, o null si no hay ronda o se acabaron las candidatas. */
    public Movie currentMovie() {
        return cardIndex < candidates.size() ? candidates.get(cardIndex) : null;
    }

    public boolean candidatesExhausted() {
        return !candidates.isEmpty() && cardIndex >= candidates.size();
    }

    public boolean matchFound() { return matchedMovieId != null; }
    public Long matchedMovieId() { return matchedMovieId; }

    /** Título de la película ganadora (o "Película #id" si no estaba entre las candidatas locales). */
    public String matchedTitle() {
        if (matchedMovieId == null) return null;
        return matchedMovie != null ? matchedMovie.title() : "Película #" + matchedMovieId;
    }

    public Movie matchedMovie() { return matchedMovie; }
    public PlayerRole role() { return role; }
    public Long roleMovieId() { return roleMovieId; }
    public String roleMovieTitle() { return roleMovieTitle; }
    /** Pista genérica del IMPOSTOR o pista de nivel actual de CINEPHILE. */
    public String hint() { return hint; }
    public Integer hintLevel() { return hintLevel; }
    public Integer maxLevel() { return maxLevel; }

    // ---------- Internos ----------

    private void resetRound() {
        roundStarted = false;
        candidates = List.of();
        cardIndex = 0;
        matchedMovieId = null;
        matchedMovie = null;
        role = null;
        roleMovieId = null;
        roleMovieTitle = null;
        hint = null;
        hintLevel = null;
        maxLevel = null;
    }

    private void markMatch(long movieId) {
        matchedMovieId = movieId;
        matchedMovie = candidates.stream().filter(m -> m.id() == movieId).findFirst().orElse(null);
        log("¡Match! " + matchedTitle());
    }

    private void log(String line) {
        events.add(line);
        if (events.size() > MAX_EVENTS) {
            events.remove(0);
        }
    }

    private void changed() {
        onChange.run();
    }

    private static String text(Map<String, Object> p, String key) {
        Object v = p.get(key);
        return v instanceof String s && !s.isBlank() ? s : null;
    }

    private static Long number(Map<String, Object> p, String key) {
        return p.get(key) instanceof Number n ? n.longValue() : null;
    }

    private static PlayerRole parseRole(String value) {
        if (value == null) return null;
        try {
            return PlayerRole.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
