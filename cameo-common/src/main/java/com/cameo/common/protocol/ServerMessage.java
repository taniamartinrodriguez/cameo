package com.cameo.common.protocol;

import java.util.Map;

/** Mensaje servidor → cliente, serializable a JSON. */
public record ServerMessage(ServerMessageType type, Map<String, Object> payload) {
    public ServerMessage {
        payload = payload == null ? Map.of() : Map.copyOf(payload);
    }
}
