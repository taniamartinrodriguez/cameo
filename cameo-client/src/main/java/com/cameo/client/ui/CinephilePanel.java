package com.cameo.client.ui;

import com.cameo.client.state.RoomState;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Cinephile Challenge: muestra la pista recibida al iniciar la ronda (nivel 1). */
final class CinephilePanel extends ModePanel {
    private final RoomState state;
    private final VBox content = new VBox(14);

    CinephilePanel(RoomState state) {
        this.state = state;
        setPadding(new Insets(40, 28, 12, 28));
        setAlignment(Pos.TOP_CENTER);
        content.setAlignment(Pos.CENTER_LEFT);
        content.getStyleClass().add("card");
        content.setMaxWidth(760);
        getChildren().add(content);
        refresh();
    }

    @Override
    void refresh() {
        content.getChildren().clear();
        if (state.hint() == null) {
            Label t = new Label("¿Qué película es?");
            t.getStyleClass().add("card-title");
            Label d = new Label("Pulsa «Iniciar Ronda» para recibir la primera pista. "
                    + "Cada jugador inicia su propia ronda.");
            d.getStyleClass().add("muted");
            d.setWrapText(true);
            content.getChildren().addAll(t, d);
            return;
        }
        int level = state.hintLevel() == null ? 1 : state.hintLevel();
        int max = state.maxLevel() == null ? level : state.maxLevel();
        Label head = new Label("PISTA " + level + " DE " + max);
        head.getStyleClass().add("section-title");
        Label hint = new Label(state.hint());
        hint.getStyleClass().add("hint-text");
        hint.setWrapText(true);
        content.getChildren().addAll(head, hint);
    }
}
