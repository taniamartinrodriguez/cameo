package com.cameo.server.mediator;

import static org.junit.jupiter.api.Assertions.*;

import com.cameo.common.model.*;
import com.cameo.common.protocol.ServerMessage;
import com.cameo.common.protocol.ServerMessageType;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GameRoomMediatorTest {
    private static class Inbox implements RoomEventListener {
        final List<ServerMessage> messages = new ArrayList<>();
        @Override public void onMessage(ServerMessage m) { messages.add(m); }
        long count(ServerMessageType t) { return messages.stream().filter(m -> m.type() == t).count(); }
    }

    private final Movie movie = new Movie(42, "Interstellar", List.of("Sci-Fi"), 8.6, 169, "...");
    private final List<Inbox> inboxes = new ArrayList<>();
    private final List<Player> players = new ArrayList<>();

    private DefaultGameRoomMediator room(GameModeType mode, int n) {
        DefaultGameRoomMediator m = new DefaultGameRoomMediator("ABCD", mode);
        for (int i = 0; i < n; i++) {
            Player p = new Player("p" + i, "Nick" + i);
            Inbox in = new Inbox();
            m.joinRoom(p);
            m.registerListener(p.id(), in);
            players.add(p);
            inboxes.add(in);
        }
        return m;
    }

    @BeforeEach
    void reset() { inboxes.clear(); players.clear(); }

    // ---------- MATCH ----------
    @Test
    void singleVoteDoesNotTriggerMatch() {
        DefaultGameRoomMediator m = room(GameModeType.MATCH, 3);
        m.submitVote("p0", 42, VoteType.YES);
        inboxes.forEach(i -> assertEquals(0, i.count(ServerMessageType.MATCH_FOUND)));
    }

    @Test
    void anyNoPreventsMatch() {
        DefaultGameRoomMediator m = room(GameModeType.MATCH, 3);
        m.submitVote("p0", 42, VoteType.YES);
        m.submitVote("p1", 42, VoteType.YES);
        m.submitVote("p2", 42, VoteType.NO);
        inboxes.forEach(i -> assertEquals(0, i.count(ServerMessageType.MATCH_FOUND)));
    }

    @Test
    void maybeDoesNotCountAsYes() {
        DefaultGameRoomMediator m = room(GameModeType.MATCH, 2);
        m.submitVote("p0", 42, VoteType.YES);
        m.submitVote("p1", 42, VoteType.MAYBE);
        inboxes.forEach(i -> assertEquals(0, i.count(ServerMessageType.MATCH_FOUND)));
    }

    @Test
    void yesVotesForDifferentMoviesDoNotMatch() {
        DefaultGameRoomMediator m = room(GameModeType.MATCH, 2);
        m.submitVote("p0", 1, VoteType.YES);
        m.submitVote("p1", 2, VoteType.YES);
        inboxes.forEach(i -> assertEquals(0, i.count(ServerMessageType.MATCH_FOUND)));
    }

    @Test
    void allYesOnSameMovieNotifiesMatchExactlyOnce() {
        DefaultGameRoomMediator m = room(GameModeType.MATCH, 3);
        m.submitVote("p0", 42, VoteType.YES);
        m.submitVote("p1", 42, VoteType.YES);
        m.submitVote("p2", 42, VoteType.YES);
        m.submitVote("p2", 42, VoteType.YES); // repetido
        for (Inbox i : inboxes) {
            assertEquals(1, i.count(ServerMessageType.MATCH_FOUND));
            ServerMessage msg = i.messages.stream()
                    .filter(x -> x.type() == ServerMessageType.MATCH_FOUND).findFirst().orElseThrow();
            assertEquals(42L, msg.payload().get("movieId"));
        }
    }

    @Test
    void individualVotesAreNeverSentToAnyone() {
        DefaultGameRoomMediator m = room(GameModeType.MATCH, 3);
        m.submitVote("p0", 42, VoteType.YES);
        m.submitVote("p1", 42, VoteType.NO);
        inboxes.forEach(i -> assertTrue(i.messages.stream()
                .noneMatch(x -> x.type() != ServerMessageType.PLAYER_JOINED)));
    }

    @Test
    void matchTriggersWhenRemainingPlayersAlreadyVotedYesAndDissenterLeaves() {
        DefaultGameRoomMediator m = room(GameModeType.MATCH, 3);
        m.submitVote("p0", 42, VoteType.YES);
        m.submitVote("p1", 42, VoteType.YES);
        m.submitVote("p2", 42, VoteType.NO);
        m.leaveRoom("p2");
        assertEquals(1, inboxes.get(0).count(ServerMessageType.MATCH_FOUND));
    }

    @Test
    void submitVoteReturnsTrueOnlyForTheVoteThatCompletesTheMatch() {
        DefaultGameRoomMediator m = room(GameModeType.MATCH, 2);
        assertFalse(m.submitVote("p0", 42, VoteType.YES));
        assertTrue(m.submitVote("p1", 42, VoteType.YES));
        assertFalse(m.submitVote("p1", 42, VoteType.YES)); // match ya notificado
    }

    @Test
    void playerJoinedNeverExposesPlayerIds() {
        DefaultGameRoomMediator m = room(GameModeType.MATCH, 1);
        m.joinRoom(new Player("secret-id", "Late"));
        assertEquals(1, inboxes.get(0).count(ServerMessageType.PLAYER_JOINED));
        assertFalse(inboxes.get(0).messages.toString().contains("secret-id"));
        assertTrue(inboxes.get(0).messages.toString().contains("Late"));
    }

    @Test
    void playerLeftNotifiesRemainingPlayersWithNicknameOnly() {
        DefaultGameRoomMediator m = room(GameModeType.MATCH, 3);
        m.leaveRoom("p1");
        assertEquals(1, inboxes.get(0).count(ServerMessageType.PLAYER_LEFT));
        assertEquals(1, inboxes.get(2).count(ServerMessageType.PLAYER_LEFT));
        assertEquals(0, inboxes.get(1).count(ServerMessageType.PLAYER_LEFT)); // el que sale no recibe
        ServerMessage left = inboxes.get(0).messages.stream()
                .filter(x -> x.type() == ServerMessageType.PLAYER_LEFT).findFirst().orElseThrow();
        assertEquals(java.util.Map.of("nickname", "Nick1"), left.payload());
    }

    @Test
    void leavingUnknownPlayerNotifiesNobody() {
        DefaultGameRoomMediator m = room(GameModeType.MATCH, 2);
        m.leaveRoom("ghost");
        inboxes.forEach(i -> assertEquals(0, i.count(ServerMessageType.PLAYER_LEFT)));
    }

    @Test
    void votingOutsideMatchModeIsRejected() {
        DefaultGameRoomMediator m = room(GameModeType.IMPOSTOR, 2);
        assertThrows(IllegalStateException.class, () -> m.submitVote("p0", 1, VoteType.YES));
    }

    @Test
    void unknownPlayerCannotVote() {
        DefaultGameRoomMediator m = room(GameModeType.MATCH, 1);
        assertThrows(IllegalArgumentException.class, () -> m.submitVote("ghost", 1, VoteType.YES));
    }

    // ---------- IMPOSTOR ----------
    @Test
    void exactlyOneImpostorAndHeNeverGetsTheTitle() {
        DefaultGameRoomMediator m = room(GameModeType.IMPOSTOR, 5);
        m.assignRoles(movie, "Una película del espacio");

        int impostors = 0;
        for (Inbox i : inboxes) {
            assertEquals(1, i.count(ServerMessageType.ROLE_ASSIGNED));
            ServerMessage role = i.messages.stream()
                    .filter(x -> x.type() == ServerMessageType.ROLE_ASSIGNED).findFirst().orElseThrow();
            if (PlayerRole.IMPOSTOR.name().equals(role.payload().get("role"))) {
                impostors++;
                assertFalse(role.payload().toString().contains("Interstellar"));
                assertFalse(role.payload().containsKey("title"));
                assertEquals("Una película del espacio", role.payload().get("hint"));
            } else {
                assertEquals(PlayerRole.CREW.name(), role.payload().get("role"));
                assertEquals("Interstellar", role.payload().get("title"));
            }
        }
        assertEquals(1, impostors);
    }

    @Test
    void roleMessageDoesNotIdentifyTheImpostorToOthers() {
        DefaultGameRoomMediator m = room(GameModeType.IMPOSTOR, 4);
        m.assignRoles(movie, "pista");
        for (Inbox i : inboxes) {
            i.messages.stream().filter(x -> x.type() == ServerMessageType.ROLE_ASSIGNED).forEach(x -> {
                String s = x.payload().toString();
                // un mensaje de rol solo habla de "su" rol: no menciona ids ni nicks de jugadores
                players.forEach(p -> {
                    assertFalse(s.contains(p.id()));
                    assertFalse(s.contains(p.nickname()));
                });
            });
        }
    }

    @Test
    void rolesNeedAtLeastTwoPlayersAndImpostorMode() {
        assertThrows(IllegalStateException.class,
                () -> room(GameModeType.IMPOSTOR, 1).assignRoles(movie, "x"));
        reset();
        assertThrows(IllegalStateException.class,
                () -> room(GameModeType.MATCH, 3).assignRoles(movie, "x"));
    }

    // ---------- CLUES ----------
    @Test
    void broadcastClueReachesEveryone() {
        DefaultGameRoomMediator m = room(GameModeType.IMPOSTOR, 3);
        m.broadcastClue("p1", "Hay una nave");
        inboxes.forEach(i -> assertEquals(1, i.count(ServerMessageType.CLUE)));
    }
}
