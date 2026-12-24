package com.cameo.client.ui;

import com.cameo.client.state.RoomState;
import com.cameo.common.model.Movie;
import com.cameo.common.model.VoteType;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** CineMatch: tarjeta de la película actual con votos NO / QUIZÁ / SÍ y aviso de match. */
final class MatchPanel extends ModePanel {
    interface VoteHandler {
        void vote(Movie movie, VoteType type);
    }

    private final RoomState state;
    private final VoteHandler handler;
    private final VBox content = new VBox(18);
    private final Label error = new Label();
    private boolean busy;

    MatchPanel(RoomState state, VoteHandler handler) {
        this.state = state;
        this.handler = handler;
        setPadding(new Insets(24, 28, 12, 28));
        setAlignment(Pos.TOP_CENTER);
        error.getStyleClass().add("error-label");
        error.setWrapText(true);
        getChildren().addAll(content, error);
        refresh();
    }

    @Override
    void refresh() {
        content.getChildren().clear();
        content.setAlignment(Pos.TOP_CENTER);

        if (state.matchFound()) {
            content.getChildren().add(matchBanner());
            return;
        }
        Movie movie = state.currentMovie();
        if (movie != null) {
            MovieCard card = new MovieCard(movie);
            card.setMaxWidth(720);
            content.getChildren().addAll(card, voteButtons(movie));
        } else if (state.candidatesExhausted()) {
            content.getChildren().add(message("Ya has votado todas las películas.",
                    "Esperando al resto del grupo… o pulsa «Iniciar Ronda» para repetir."));
        } else if (state.roundStarted()) {
            content.getChildren().add(message("Ninguna película cumple los filtros.",
                    "Prueba con otro género o una nota mínima más baja."));
        } else {
            content.getChildren().add(message("Todavía no hay ronda.",
                    "Pulsa «Iniciar Ronda». Cada jugador inicia la suya con los mismos filtros."));
        }
    }

    private VBox matchBanner() {
        Label head = new Label("¡MATCH!");
        head.getStyleClass().add("muted");
        Label title = new Label(state.matchedTitle());
        title.getStyleClass().add("match-title");
        title.setWrapText(true);
        VBox box = new VBox(8, head, title);
        Movie m = state.matchedMovie();
        if (m != null) {
            Label meta = new Label(MovieCard.meta(m));
            meta.getStyleClass().add("card-meta");
            box.getChildren().add(meta);
        }
        Label sub = new Label("Todo el grupo ha votado SÍ a esta película.");
        sub.getStyleClass().add("card-text");
        box.getChildren().add(sub);
        box.getStyleClass().add("match-banner");
        box.setMaxWidth(720);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private HBox voteButtons(Movie movie) {
        Button no = vote("NO", "vote-no", movie, VoteType.NO);
        Button maybe = vote("QUIZÁ", "vote-maybe", movie, VoteType.MAYBE);
        Button yes = vote("SÍ", "vote-yes", movie, VoteType.YES);
        HBox row = new HBox(18, no, maybe, yes);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private Button vote(String text, String styleClass, Movie movie, VoteType type) {
        Button b = new Button(text);
        b.getStyleClass().addAll("vote-button", styleClass);
        b.setDisable(busy);
        b.setOnAction(e -> handler.vote(movie, type));
        return b;
    }

    private VBox message(String title, String detail) {
        Label t = new Label(title);
        t.getStyleClass().add("card-title");
        Label d = new Label(detail);
        d.getStyleClass().add("muted");
        d.setWrapText(true);
        VBox box = new VBox(8, t, d);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(60, 0, 0, 0));
        return box;
    }

    @Override
    void setBusy(boolean busy) {
        this.busy = busy;
        refresh();
    }

    @Override
    void setError(String message) {
        error.setText(message == null ? "" : message);
    }
}
