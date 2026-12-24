package com.cameo.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cameo.common.protocol.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ProtocolSerializationTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void clientMessageRoundTrip() throws Exception {
        ClientMessage msg = new ClientMessage(ClientMessageType.VOTE, "AB12", "p1",
                Map.of("movieId", 5, "vote", "YES"));
        ClientMessage back = mapper.readValue(mapper.writeValueAsString(msg), ClientMessage.class);
        assertEquals(msg, back);
    }

    @Test
    void serverMessageRoundTrip() throws Exception {
        ServerMessage msg = new ServerMessage(ServerMessageType.MATCH_FOUND, Map.of("movieId", 7));
        ServerMessage back = mapper.readValue(mapper.writeValueAsString(msg), ServerMessage.class);
        assertEquals(msg, back);
    }
}
