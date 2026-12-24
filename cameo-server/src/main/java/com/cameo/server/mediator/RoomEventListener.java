package com.cameo.server.mediator;

import com.cameo.common.protocol.ServerMessage;

/** Canal de salida hacia un único jugador (el transporte real lo implementa la capa de red). */
public interface RoomEventListener {
    void onMessage(ServerMessage message);
}
