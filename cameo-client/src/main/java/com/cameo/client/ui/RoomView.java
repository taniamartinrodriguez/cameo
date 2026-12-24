package com.cameo.client.ui;

import com.cameo.client.net.CameoApiClient;
import com.cameo.client.net.RoomPoller;
import com.cameo.client.state.RoomState;
import com.cameo.common.dto.RoomResponse;
import com.cameo.common.dto.StartRoundRequest;
import com.cameo.common.model.GameModeType;
import com.cameo.common.model.VoteType;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Sala: cabecera fija (código, modo, jugadores, salir), panel del modo y barra de controles. */
final class RoomView extends BorderPane {
    private final Navigator navigator;
    private final CameoApiClient client;
    private final RoomState state = new RoomState();
    private final RoomPoller poller;
    private final String code;
    private final GameModeType mode;

    private final FlowPane chips = new FlowPane(8, 8);
    private final Label connection = new Label();
    private final Label actionError = new Label();
    private final Button startButton = new Button("Iniciar Ronda");
    private final TextField genreField = new TextField();
    private final TextField ratingField = new TextField();
    private final ModePanel panel;

    RoomView(Navigator navigator, CameoApiClient client, RoomResponse room) {
        this.navigator = navigator;
        this.client = client;
        this.code = room.code();
        this.mode = room.mode();
        state.applyJoin(room);

        this.panel = switch (mode) {
            case MATCH -> new MatchPanel(state, this::vote);
            case CINEPHILE -> new CinephilePanel(state);
            case IMPOSTOR -> new ImpostorPanel(state, this::sendClue);
        };

        setTop(buildTop());
        setCenter(panel);
        setBottom(buildBottom());

        poller = new RoomPoller(() -> client.pollMessages(code), state::applyMessages, e -> {
            connection.setText("Conexión perdida: " + e.getMessage() + " Reintentando…");
            setBannerVisible(true);
        }, Platform::runLater);
        poller.setOnRecovered(() -> setBannerVisible(false));

        state.setOnChange(this::refresh);
        refresh();
    }

    // ---------- Construcción ----------

    private VBox buildTop() {
        Label small = new Label("CÓDIGO DE SALA");
        small.getStyleClass().add("section-title");
        Label codeLabel = new Label(code);
        codeLabel.getStyleClass().add("room-code");
        Label modeBadge = new Label(ModeNames.of(mode).toUpperCase());
        modeBadge.getStyleClass().add("mode-badge");
        VBox codeBox = new VBox(2, small, codeLabel, modeBadge);
        codeBox.setAlignment(Pos.CENTER_LEFT);

        Label playersTitle = new Label("JUGADORES");
        playersTitle.getStyleClass().add("section-title");
        VBox players = new VBox(8, playersTitle, chips);
        HBox.setHgrow(players, Priority.ALWAYS);

        Button leave = new Button("Salir");
        leave.getStyleClass().add("button-danger");
        leave.setOnAction(e -> leave(leave));

        HBox header = new HBox(40, codeBox, players, leave);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("room-header");

        connection.getStyleClass().add("warning-banner");
        connection.setMaxWidth(Double.MAX_VALUE);
        setBannerVisible(false);
        return new VBox(header, connection);
    }

    private HBox buildBottom() {
        genreField.setPromptText("Género (ej. Acción)");
        ratingField.setPromptText("Nota mínima (0-10)");
        ratingField.setPrefWidth(160);
        HBox filters = new HBox(10, genreField, ratingField);
        boolean isMatch = mode == GameModeType.MATCH;
        filters.setVisible(isMatch);
        filters.setManaged(isMatch);

        startButton.getStyleClass().add("button-primary");
        startButton.setOnAction(e -> startRound());
        actionError.getStyleClass().add("error-label");
        actionError.setWrapText(true);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox bar = new HBox(14, filters, actionError, spacer, startButton);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("controls-bar");
        bar.setPadding(new Insets(14, 28, 14, 28));
        return bar;
    }

    // ---------- Ciclo de vida ----------

    void start() {
        poller.start();
    }

    void stopPolling() {
        poller.stop();
    }

    /** Salida síncrona al cerrar la ventana: mejor esfuerzo, sin esperar más de 2 s. */
    void leaveQuietly() {
        poller.stop();
        Thread t = new Thread(() -> {
            try {
                client.leaveRoom(code);
            } catch (RuntimeException ignored) {
                // al cerrar da igual si el servidor ya no está
            }
        }, "cameo-leave");
        t.setDaemon(true);
        t.start();
        try {
            t.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ---------- Acciones ----------

    private void leave(Button button) {
        button.setDisable(true);
        poller.stop();
        Async.run(() -> { client.leaveRoom(code); return Boolean.TRUE; },
                ok -> navigator.showLobby(null),
                e -> navigator.showLobby("No se pudo avisar al servidor de tu salida: " + e.getMessage()));
    }

    private void startRound() {
        actionError.setText("");
        String genre = null;
        Double minRating = null;
        if (mode == GameModeType.MATCH) {
            String g = genreField.getText() == null ? "" : genreField.getText().strip();
            genre = g.isEmpty() ? null : g;
            String r = ratingField.getText() == null ? "" : ratingField.getText().strip().replace(',', '.');
            if (!r.isEmpty()) {
                try {
                    minRating = Double.parseDouble(r);
                } catch (NumberFormatException e) {
                    minRating = -1.0;
                }
                if (minRating < 0 || minRating > 10) {
                    actionError.setText("La nota mínima debe estar entre 0 y 10.");
                    return;
                }
            }
        }
        StartRoundRequest filters = new StartRoundRequest(null, genre, minRating, null);
        startButton.setDisable(true);
        Async.run(() -> client.startRound(code, filters), response -> {
            startButton.setDisable(false);
            state.applyStart(response);
        }, e -> {
            startButton.setDisable(false);
            actionError.setText(e.getMessage());
        });
    }

    private void vote(com.cameo.common.model.Movie movie, VoteType type) {
        panel.setError("");
        panel.setBusy(true);
        Async.run(() -> client.submitVote(code, movie.id(), type), response -> {
            panel.setBusy(false);
            state.applyVote(response);
            state.advance();
        }, e -> {
            panel.setBusy(false);
            panel.setError("No se pudo registrar el voto: " + e.getMessage());
        });
    }

    private void sendClue(String text) {
        panel.setError("");
        panel.setBusy(true);
        Async.run(() -> { client.sendClue(code, text); return Boolean.TRUE; }, ok -> {
            panel.setBusy(false);
            ((ImpostorPanel) panel).clearInput();
        }, e -> {
            panel.setBusy(false);
            panel.setError("No se pudo enviar el mensaje: " + e.getMessage());
        });
    }

    // ---------- Pintado ----------

    private void refresh() {
        chips.getChildren().clear();
        for (String nick : state.nicknames()) {
            Label chip = new Label(nick);
            chip.getStyleClass().add("chip");
            chips.getChildren().add(chip);
        }
        panel.refresh();
    }

    private void setBannerVisible(boolean visible) {
        connection.setVisible(visible);
        connection.setManaged(visible);
    }
}
