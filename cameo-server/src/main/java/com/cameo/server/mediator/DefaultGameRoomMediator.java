package com.cameo.server.mediator;

import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Movie;
import com.cameo.common.model.Player;
import com.cameo.common.model.PlayerRole;
import com.cameo.common.model.VoteType;
import com.cameo.common.protocol.ServerMessage;
import com.cameo.common.protocol.ServerMessageType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Implementación thread-safe: todo el estado de la sala se protege con un único monitor. */
public class DefaultGameRoomMediator implements GameRoomMediator {
    private final String roomCode;
    private final GameModeType mode;
    private final Random random;

    private final Map<String, Player> players = new LinkedHashMap<>();
    private final Map<String, RoomEventListener> listeners = new HashMap<>();
    /** movieId -> (playerId -> voto). Nunca se emite hacia los clientes. */
    private final Map<Long, Map<String, VoteType>> votes = new HashMap<>();
    private final Set<Long> matchedMovies = new HashSet<>();

    public DefaultGameRoomMediator(String roomCode, GameModeType mode) {
        this(roomCode, mode, new Random());
    }

    public DefaultGameRoomMediator(String roomCode, GameModeType mode, Random random) {
        this.roomCode = roomCode;
        this.mode = mode;
        this.random = random;
    }

    @Override
    public synchronized void joinRoom(Player player) {
        if (players.putIfAbsent(player.id(), player) != null) {
            throw new IllegalStateException("Jugador ya en la sala: " + player.id());
        }
        broadcast(new ServerMessage(ServerMessageType.PLAYER_JOINED,
                Map.of("nickname", player.nickname())));
    }

    @Override
    public synchronized void leaveRoom(String playerId) {
        Player left = players.remove(playerId);
        if (left == null) {
            return;
        }
        listeners.remove(playerId);
        votes.values().forEach(v -> v.remove(playerId));
        broadcast(new ServerMessage(ServerMessageType.PLAYER_LEFT, Map.of("nickname", left.nickname())));
        // Los que quedan pueden haber completado un match.
        new ArrayList<>(votes.keySet()).forEach(this::checkMatch);
    }

    @Override
    public synchronized void registerListener(String playerId, RoomEventListener listener) {
        requirePlayer(playerId);
        listeners.put(playerId, listener);
    }

    @Override
    public synchronized boolean submitVote(String playerId, long movieId, VoteType vote) {
        if (mode != GameModeType.MATCH) {
            throw new IllegalStateException("Votar solo está permitido en modo MATCH");
        }
        requirePlayer(playerId);
        votes.computeIfAbsent(movieId, k -> new HashMap<>()).put(playerId, vote);
        return checkMatch(movieId);
    }

    /** @return true si en esta comprobación se acaba de producir el match de la película. */
    private boolean checkMatch(long movieId) {
        Map<String, VoteType> movieVotes = votes.get(movieId);
        if (movieVotes == null || players.isEmpty() || matchedMovies.contains(movieId)) {
            return false;
        }
        boolean allYes = players.keySet().stream()
                .allMatch(id -> movieVotes.get(id) == VoteType.YES);
        if (allYes) {
            matchedMovies.add(movieId);
            broadcast(new ServerMessage(ServerMessageType.MATCH_FOUND, Map.of("movieId", movieId)));
        }
        return allYes;
    }

    @Override
    public synchronized void broadcastClue(String playerId, String text) {
        Player sender = requirePlayer(playerId);
        broadcast(new ServerMessage(ServerMessageType.CLUE,
                Map.of("from", sender.nickname(), "text", text)));
    }

    @Override
    public synchronized void assignRoles(Movie movie, String genericHint) {
        if (mode != GameModeType.IMPOSTOR) {
            throw new IllegalStateException("Los roles solo existen en modo IMPOSTOR");
        }
        if (players.size() < 2) {
            throw new IllegalStateException("Se necesitan al menos 2 jugadores");
        }
        List<String> ids = new ArrayList<>(players.keySet());
        String impostorId = ids.get(random.nextInt(ids.size()));
        for (String id : ids) {
            Map<String, Object> payload = new HashMap<>();
            if (id.equals(impostorId)) {
                payload.put("role", PlayerRole.IMPOSTOR.name());
                payload.put("hint", genericHint);
            } else {
                payload.put("role", PlayerRole.CREW.name());
                payload.put("movieId", movie.id());
                payload.put("title", movie.title());
            }
            sendTo(id, new ServerMessage(ServerMessageType.ROLE_ASSIGNED, payload));
        }
    }

    @Override
    public synchronized List<Player> getPlayers() {
        return List.copyOf(players.values());
    }

    private Player requirePlayer(String playerId) {
        Player p = players.get(playerId);
        if (p == null) {
            throw new IllegalArgumentException("Jugador no está en la sala " + roomCode + ": " + playerId);
        }
        return p;
    }

    private void sendTo(String playerId, ServerMessage message) {
        RoomEventListener l = listeners.get(playerId);
        if (l != null) {
            l.onMessage(message);
        }
    }

    private void broadcast(ServerMessage message) {
        new ArrayList<>(listeners.values()).forEach(l -> l.onMessage(message));
    }
}
