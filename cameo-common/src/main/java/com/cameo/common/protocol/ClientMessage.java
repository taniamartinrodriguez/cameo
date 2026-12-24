package com.cameo.common.protocol;

import java.util.Map;

/** Mensaje cliente → servidor, serializable a JSON. */
public record ClientMessage(ClientMessageType type, String roomCode, String playerId,
                            Map<String, Object> payload) {
    public ClientMessage {
        payload = payload == null ? Map.of() : Map.copyOf(payload);
    }
}
