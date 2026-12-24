package com.cameo.client.ui;

import com.cameo.client.state.RoomState;
import com.cameo.common.model.PlayerRole;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Impostor de Cine: rol propio (solo lo ve este jugador) y zona de mensajes/pistas de la sala. */
final class ImpostorPanel extends ModePanel {
    static final int MAX_CLUE_CHARS = 280;

    private final RoomState state;
    private final Consumer<String> sendClue;
    private final VBox rolePane = new VBox(10);
    private final ListView<String> log = new ListView<>();
    private final TextField clueField = new TextField();
    private final Button sendButton = new Button("Enviar");
    private final Label error = new Label();

    ImpostorPanel(RoomState state, Consumer<String> sendClue) {
        this.state = state;
        this.sendClue = sendClue;
        setPadding(new Insets(24, 28, 12, 28));

        rolePane.getStyleClass().add("card");
        rolePane.setAlignment(Pos.CENTER_LEFT);

        Label logTitle = new Label("MENSAJES Y PISTAS DE LA SALA");
        logTitle.getStyleClass().add("section-title");
        VBox.setVgrow(log, Priority.ALWAYS);
        log.setFocusTraversable(false);

        clueField.setPromptText("Escribe una pista o mensaje para la sala…");
        clueField.setTextFormatter(new TextFormatter<String>(c ->
                c.getControlNewText().length() > MAX_CLUE_CHARS ? null : c));
        HBox.setHgrow(clueField, Priority.ALWAYS);
        sendButton.getStyleClass().add("button-primary");
        sendButton.setOnAction(e -> submit());
        clueField.setOnAction(e -> submit());
        HBox input = new HBox(10, clueField, sendButton);

        error.getStyleClass().add("error-label");
        error.setWrapText(true);
        getChildren().addAll(rolePane, logTitle, log, input, error);
        refresh();
    }

    private void submit() {
        String text = clueField.getText() == null ? "" : clueField.getText().strip();
        if (!text.isEmpty()) {
            sendClue.accept(text);
        }
    }

    /** Vacía el campo tras un envío correcto. */
    void clearInput() {
        clueField.clear();
    }

    @Override
    void refresh() {
        rolePane.getChildren().clear();
        PlayerRole role = state.role();
        if (role == null) {
            Label t = new Label("Esperando el reparto de roles");
            t.getStyleClass().add("card-title");
            Label d = new Label("Cuando haya al menos 2 jugadores, cualquiera puede pulsar «Iniciar Ronda». "
                    + "Cada uno verá aquí su rol, solo en su pantalla.");
            d.getStyleClass().add("muted");
            d.setWrapText(true);
            rolePane.getChildren().addAll(t, d);
        } else if (role == PlayerRole.CREW) {
            Label badge = badge("TRIPULACIÓN", "role-crew");
            Label intro = new Label("La película es:");
            intro.getStyleClass().add("muted");
            Label title = new Label(state.roleMovieTitle() == null ? "?" : state.roleMovieTitle());
            title.getStyleClass().add("role-movie");
            title.setWrapText(true);
            Label tip = new Label("Da pistas sin ser demasiado obvio: hay un impostor que no la conoce.");
            tip.getStyleClass().add("muted");
            tip.setWrapText(true);
            rolePane.getChildren().addAll(badge, intro, title, tip);
        } else {
            Label badge = badge("IMPOSTOR", "role-impostor");
            Label intro = new Label("No conoces la película. Tu única pista:");
            intro.getStyleClass().add("muted");
            Label hint = new Label(state.hint() == null ? "—" : state.hint());
            hint.getStyleClass().add("hint-text");
            hint.setWrapText(true);
            Label tip = new Label("Disimula y deduce cuál es la película a partir de lo que dicen los demás.");
            tip.getStyleClass().add("muted");
            tip.setWrapText(true);
            rolePane.getChildren().addAll(badge, intro, hint, tip);
        }
        log.getItems().setAll(state.eventLog());
        if (!log.getItems().isEmpty()) {
            log.scrollTo(log.getItems().size() - 1);
        }
    }

    private static Label badge(String text, String styleClass) {
        Label b = new Label(text);
        b.getStyleClass().addAll("role-badge", styleClass);
        return b;
    }

    @Override
    void setBusy(boolean busy) {
        sendButton.setDisable(busy);
    }

    @Override
    void setError(String message) {
        error.setText(message == null ? "" : message);
    }
}
