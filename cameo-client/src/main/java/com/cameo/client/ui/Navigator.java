package com.cameo.client.ui;

import com.cameo.client.net.CameoApiClient;
import com.cameo.common.dto.RoomResponse;
import javafx.scene.Scene;

/** Navegación entre pantallas dentro de una única escena. */
public final class Navigator {
    private final Scene scene;
    private RoomView currentRoom;

    public Navigator(Scene scene) {
        this.scene = scene;
    }

    /** @param notice mensaje opcional para el lobby (por ejemplo, un fallo al salir). */
    public void showLobby(String notice) {
        disposeRoom();
        scene.setRoot(new LobbyView(this, notice));
    }

    void showRoom(CameoApiClient client, RoomResponse room) {
        disposeRoom();
        currentRoom = new RoomView(this, client, room);
        scene.setRoot(currentRoom);
        currentRoom.start();
    }

    /** Al cerrar la aplicación: sale de la sala (mejor esfuerzo, espera máx. 2 s). */
    public void shutdown() {
        if (currentRoom != null) {
            currentRoom.leaveQuietly();
            currentRoom = null;
        }
    }

    private void disposeRoom() {
        if (currentRoom != null) {
            currentRoom.stopPolling();
            currentRoom = null;
        }
    }
}
