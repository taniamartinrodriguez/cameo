package com.cameo.client.ui;

import javafx.scene.layout.VBox;

/** Panel central de la sala; cada modo de juego tiene el suyo. */
abstract class ModePanel extends VBox {
    ModePanel() {
        super(18);
    }

    /** Repinta el panel a partir del {@code RoomState}. */
    abstract void refresh();

    /** Hay una petición en curso (voto, pista...). */
    void setBusy(boolean busy) { }

    /** Muestra (o limpia con null/vacío) un error de la última acción del panel. */
    void setError(String message) { }
}
