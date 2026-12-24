package com.cameo.client.ui;

import com.cameo.client.net.ApiClientException;
import com.cameo.client.net.CameoApiClient;
import com.cameo.common.dto.RoomResponse;
import com.cameo.common.model.GameModeType;
import java.util.Locale;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/** Pantalla de inicio: servidor, nickname, crear sala o unirse con código. */
final class LobbyView extends StackPane {
    static final String DEFAULT_SERVER_URL = "http://127.0.0.1:8080";
    private static final int MAX_NICKNAME = 20;
    private static final int CODE_LENGTH = 4;

    private final Navigator navigator;
    private final TextField serverField = new TextField(DEFAULT_SERVER_URL);
    private final TextField nicknameField = new TextField();
    private final ComboBox<GameModeType> modeBox = new ComboBox<>();
    private final TextField codeField = new TextField();
    private final Button createButton = new Button("Crear sala");
    private final Button joinButton = new Button("Unirse");
    private final Label error = new Label();

    LobbyView(Navigator navigator, String notice) {
        this.navigator = navigator;
        setAlignment(Pos.CENTER);
        setPadding(new Insets(24));

        Label logo = new Label("CAMEO");
        logo.getStyleClass().add("logo");
        Label tagline = new Label("Cine y series para jugar en grupo");
        tagline.getStyleClass().add("tagline");

        nicknameField.setPromptText("Tu nickname");
        nicknameField.setTextFormatter(new TextFormatter<String>(c ->
                c.getControlNewText().length() > MAX_NICKNAME ? null : c));
        serverField.setPromptText(DEFAULT_SERVER_URL);

        modeBox.getItems().setAll(GameModeType.values());
        modeBox.getSelectionModel().selectFirst();
        modeBox.setMaxWidth(Double.MAX_VALUE);
        modeBox.setConverter(new StringConverter<>() {
            @Override public String toString(GameModeType m) { return ModeNames.of(m); }
            @Override public GameModeType fromString(String s) { return null; }
        });
        HBox.setHgrow(modeBox, Priority.ALWAYS);
        createButton.getStyleClass().add("button-primary");
        createButton.setOnAction(e -> create());

        codeField.setPromptText("Código (4 caracteres)");
        codeField.setTextFormatter(new TextFormatter<String>(c -> {
            String text = c.getControlNewText().toUpperCase(Locale.ROOT);
            if (text.length() > CODE_LENGTH || !text.matches("[A-Z0-9]*")) return null;
            c.setText(c.getText().toUpperCase(Locale.ROOT));
            return c;
        }));
        HBox.setHgrow(codeField, Priority.ALWAYS);
        codeField.setOnAction(e -> join());
        joinButton.setOnAction(e -> join());

        error.getStyleClass().add("error-label");
        error.setWrapText(true);
        error.setText(notice == null ? "" : notice);

        VBox card = new VBox(12,
                section("SERVIDOR"), serverField,
                section("JUGADOR"), nicknameField,
                section("CREAR SALA"), new HBox(10, modeBox, createButton),
                section("UNIRSE A UNA SALA"), new HBox(10, codeField, joinButton),
                error);
        card.getStyleClass().add("card");
        card.setMaxWidth(480);
        card.setPadding(new Insets(28));

        VBox column = new VBox(8, logo, tagline, card);
        column.setAlignment(Pos.CENTER);
        VBox.setMargin(card, new Insets(18, 0, 0, 0));
        getChildren().add(column);
        Platform.runLater(nicknameField::requestFocus);
    }

    private static Label section(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("section-title");
        return l;
    }

    private void create() {
        GameModeType mode = modeBox.getValue();
        connect(c -> {
            String code = c.createRoom(mode);
            return c.joinRoom(code, nickname());
        });
    }

    private void join() {
        String code = codeField.getText() == null ? "" : codeField.getText().strip();
        if (code.length() != CODE_LENGTH) {
            error.setText("El código de sala tiene " + CODE_LENGTH + " caracteres.");
            return;
        }
        connect(c -> c.joinRoom(code, nickname()));
    }

    private String nickname() {
        return nicknameField.getText().strip();
    }

    /** Valida los campos, crea un cliente nuevo (nuevo playerId) y ejecuta la acción en segundo plano. */
    private void connect(java.util.function.Function<CameoApiClient, RoomResponse> action) {
        error.setText("");
        if (nicknameField.getText() == null || nicknameField.getText().isBlank()) {
            error.setText("Escribe un nickname.");
            return;
        }
        CameoApiClient client;
        try {
            client = new CameoApiClient(serverField.getText());
        } catch (ApiClientException e) {
            error.setText(e.getMessage());
            return;
        }
        setBusy(true);
        Async.run(() -> action.apply(client), room -> navigator.showRoom(client, room), e -> {
            setBusy(false);
            error.setText(describe(e));
        });
    }

    private static String describe(ApiClientException e) {
        return switch (e.getStatusCode()) {
            case 0 -> e.getMessage() + ". ¿Está el servidor encendido y la URL es correcta?";
            case 404 -> "Esa sala no existe. Revisa el código.";
            default -> e.getMessage();
        };
    }

    private void setBusy(boolean busy) {
        createButton.setDisable(busy);
        joinButton.setDisable(busy);
    }
}
