package com.cameo.server.mediator;

import com.cameo.common.model.Movie;
import com.cameo.common.model.Player;
import com.cameo.common.model.VoteType;
import java.util.List;

/** Mediador: única vía de comunicación entre los jugadores de una sala. */
public interface GameRoomMediator {
    void joinRoom(Player player);

    void leaveRoom(String playerId);

    /** Asocia el canal de salida de un jugador ya unido a la sala. */
    void registerListener(String playerId, RoomEventListener listener);

    /**
     * MATCH: registra el voto sin revelarlo; emite MATCH_FOUND si todos votan YES a la misma película.
     *
     * @return true si este voto completó el match
     */
    boolean submitVote(String playerId, long movieId, VoteType vote);

    /** Envía una pista/chat a todos los jugadores. */
    void broadcastClue(String playerId, String text);

    /** IMPOSTOR: reparte roles; cada jugador solo recibe el suyo. */
    void assignRoles(Movie movie, String genericHint);

    List<Player> getPlayers();
}
