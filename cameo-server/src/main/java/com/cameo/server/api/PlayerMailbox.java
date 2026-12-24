package com.cameo.server.api;

import com.cameo.common.protocol.ServerMessage;
import com.cameo.common.protocol.ServerMessageType;
import com.cameo.server.mediator.RoomEventListener;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

/** Buzón de UN jugador: acumula lo que el mediador le envía hasta que lo recoge por HTTP. */
class PlayerMailbox implements RoomEventListener {
    static final int CAPACITY = 1000;

    private final Deque<ServerMessage> queue = new ArrayDeque<>();

    @Override
    public synchronized void onMessage(ServerMessage message) {
        if (queue.size() >= CAPACITY) {
            queue.removeFirst();
        }
        queue.addLast(message);
    }

    /** Devuelve y vacía el buzón. */
    synchronized List<ServerMessage> drain() {
        List<ServerMessage> all = new ArrayList<>(queue);
        queue.clear();
        return all;
    }

    /** Extrae el primer mensaje del tipo dado (si existe), dejando el resto. */
    synchronized Optional<ServerMessage> takeFirst(ServerMessageType type) {
        for (Iterator<ServerMessage> it = queue.iterator(); it.hasNext(); ) {
            ServerMessage m = it.next();
            if (m.type() == type) {
                it.remove();
                return Optional.of(m);
            }
        }
        return Optional.empty();
    }
}
