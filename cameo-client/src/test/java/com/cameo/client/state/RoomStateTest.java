package com.cameo.client.state;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.dto.RoomResponse;
import com.cameo.common.dto.StartRoundResponse;
import com.cameo.common.dto.VoteResponse;
import com.cameo.common.model.GameModeType;
import com.cameo.common.model.Movie;
import com.cameo.common.model.PlayerRole;
import com.cameo.common.protocol.ServerMessage;
import com.cameo.common.protocol.ServerMessageType;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RoomStateTest {
    private final Movie matrix = new Movie(603, "Matrix", List.of("Acción"), 8.2, 0, "x", 1999);
    private final Movie heat = new Movie(2, "Heat", List.of("Crimen"), 8.0, 0, "y", 1995);
    private RoomState state;
    private AtomicInteger changes;

    @BeforeEach
    void setUp() {
        state = new RoomState();
        changes = new AtomicInteger();
        state.setOnChange(changes::incrementAndGet);
    }

    private static ServerMessage msg(ServerMessageType t, Map<String, Object> payload) {
        return new ServerMessage(t, payload);
    }

    private StartRoundResponse matchStart() {
        return new StartRoundResponse(GameModeType.MATCH, List.of(matrix, heat), null, null, null, null, null, null);
    }

    @Test
    void joinSetsCodeModeAndNicknames() {
        state.applyJoin(new RoomResponse("AB12", GameModeType.IMPOSTOR, List.of("Ana", "Leo")));
        assertEquals("AB12", state.code());
        assertEquals(GameModeType.IMPOSTOR, state.mode());
        assertEquals(List.of("Ana", "Leo"), state.nicknames());
        assertEquals(1, changes.get());
    }

    @Test
    void playerJoinedAndLeftUpdateNicknames() {
        state.applyJoin(new RoomResponse("AB12", GameModeType.MATCH, List.of("Ana")));
        state.applyMessages(List.of(msg(ServerMessageType.PLAYER_JOINED, Map.of("nickname", "Leo")),
                msg(ServerMessageType.PLAYER_JOINED, Map.of("nickname", "Ana"))));  // nick repetido permitido
        assertEquals(List.of("Ana", "Leo", "Ana"), state.nicknames());
        state.applyMessages(List.of(msg(ServerMessageType.PLAYER_LEFT, Map.of("nickname", "Ana"))));
        assertEquals(List.of("Leo", "Ana"), state.nicknames()); // solo una aparición
        assertTrue(state.eventLog().stream().anyMatch(l -> l.contains("Leo se ha unido")));
        assertTrue(state.eventLog().stream().anyMatch(l -> l.contains("Ana ha salido")));
    }

    @Test
    void matchStartSetsCandidatesAndAdvancesCards() {
        state.applyStart(matchStart());
        assertEquals(matrix, state.currentMovie());
        state.advance();
        assertEquals(heat, state.currentMovie());
        assertFalse(state.candidatesExhausted());
        state.advance();
        assertNull(state.currentMovie());
        assertTrue(state.candidatesExhausted());
        state.advance(); // no pasa de largo
        assertTrue(state.candidatesExhausted());
    }

    @Test
    void roundStartedDistinguishesNoRoundFromEmptyRound() {
        assertFalse(state.roundStarted());
        state.applyStart(new StartRoundResponse(GameModeType.MATCH, List.of(), null, null, null, null, null, null));
        assertTrue(state.roundStarted());
    }

    @Test
    void emptyCandidatesAreNotConsideredExhaustedVotingDeck() {
        state.applyStart(new StartRoundResponse(GameModeType.MATCH, List.of(), null, null, null, null, null, null));
        assertNull(state.currentMovie());
        assertFalse(state.candidatesExhausted());
    }

    @Test
    void matchFoundFromPollingResolvesMovieFromCandidates() {
        state.applyStart(matchStart());
        state.applyMessages(List.of(msg(ServerMessageType.MATCH_FOUND, Map.of("movieId", 603))));
        assertTrue(state.matchFound());
        assertEquals("Matrix", state.matchedTitle());
        assertEquals(matrix, state.matchedMovie());
        assertTrue(state.eventLog().stream().anyMatch(l -> l.contains("Match")));
    }

    @Test
    void matchFoundFromVoteResponseAndUnknownMovieFallback() {
        state.applyStart(matchStart());
        state.applyVote(new VoteResponse(false, null));
        assertFalse(state.matchFound());
        state.applyVote(new VoteResponse(true, 999L));
        assertTrue(state.matchFound());
        assertEquals("Película #999", state.matchedTitle());
        assertNull(state.matchedMovie());
    }

    @Test
    void movieIdAcceptsAnyJsonNumberType() {
        state.applyMessages(List.of(msg(ServerMessageType.MATCH_FOUND, Map.of("movieId", 5L))));
        assertEquals(5L, state.matchedMovieId());
    }

    @Test
    void impostorRoleFromStartResponse() {
        state.applyStart(new StartRoundResponse(GameModeType.IMPOSTOR, null, "IMPOSTOR", null, null,
                "Es una película de Acción", null, null));
        assertEquals(PlayerRole.IMPOSTOR, state.role());
        assertEquals("Es una película de Acción", state.hint());
        assertNull(state.roleMovieTitle());
    }

    @Test
    void crewRoleFromPollingMessage() {
        state.applyMessages(List.of(msg(ServerMessageType.ROLE_ASSIGNED,
                Map.of("role", "CREW", "movieId", 603, "title", "Matrix"))));
        assertEquals(PlayerRole.CREW, state.role());
        assertEquals("Matrix", state.roleMovieTitle());
        assertEquals(603L, state.roleMovieId());
        assertNull(state.hint());
    }

    @Test
    void invalidRoleMessageIsIgnored() {
        state.applyMessages(List.of(msg(ServerMessageType.ROLE_ASSIGNED, Map.of("role", "BOSS"))));
        assertNull(state.role());
        assertEquals(0, changes.get());
    }

    @Test
    void cinephileStartKeepsHintAndLevels() {
        state.applyStart(new StartRoundResponse(GameModeType.CINEPHILE, null, null, null, null,
                "Una pista", 1, 3));
        assertEquals("Una pista", state.hint());
        assertEquals(1, state.hintLevel());
        assertEquals(3, state.maxLevel());
        assertNull(state.role());
    }

    @Test
    void newRoundResetsPreviousRoundButKeepsRoomAndLog() {
        state.applyJoin(new RoomResponse("AB12", GameModeType.MATCH, List.of("Ana")));
        state.applyStart(matchStart());
        state.applyVote(new VoteResponse(true, 603L));
        state.advance();
        state.applyStart(matchStart());
        assertFalse(state.matchFound());
        assertEquals(matrix, state.currentMovie());
        assertEquals("AB12", state.code());
        assertEquals(List.of("Ana"), state.nicknames());
        assertFalse(state.eventLog().isEmpty());
    }

    @Test
    void clueAndErrorAreLoggedAndUnknownPayloadsTolerated() {
        state.applyMessages(List.of(
                msg(ServerMessageType.CLUE, Map.of("from", "Ana", "text", "Sale una nave")),
                msg(ServerMessageType.CLUE, Map.of()),                       // sin texto: ignorado
                msg(ServerMessageType.PLAYER_JOINED, Map.of()),               // sin nick: ignorado
                msg(ServerMessageType.ERROR, Map.of())));
        assertEquals(List.of("Ana: Sale una nave", "Error del servidor"), state.eventLog());
        assertEquals(1, changes.get()); // una sola notificación por lote
    }

    @Test
    void noNotificationForEmptyOrIrrelevantBatches() {
        state.applyMessages(List.of());
        assertEquals(0, changes.get());
    }

    @Test
    void eventLogIsCappedAndReadOnly() {
        for (int i = 0; i < RoomState.MAX_EVENTS + 20; i++) {
            state.applyMessages(List.of(msg(ServerMessageType.CLUE, Map.of("from", "A", "text", "n" + i))));
        }
        assertEquals(RoomState.MAX_EVENTS, state.eventLog().size());
        assertTrue(state.eventLog().get(RoomState.MAX_EVENTS - 1).endsWith("n" + (RoomState.MAX_EVENTS + 19)));
        assertThrows(UnsupportedOperationException.class, () -> state.eventLog().add("x"));
        assertThrows(UnsupportedOperationException.class, () -> state.nicknames().add("x"));
    }
}
