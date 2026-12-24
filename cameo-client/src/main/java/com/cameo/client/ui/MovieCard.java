package com.cameo.client.ui;

import com.cameo.common.model.Movie;
import java.util.Locale;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Tarjeta con los datos de una película (solo presentación). */
final class MovieCard extends VBox {
    MovieCard(Movie movie) {
        super(10);
        getStyleClass().add("card");

        Label title = new Label(movie.title());
        title.getStyleClass().add("card-title");
        title.setWrapText(true);

        Label meta = new Label(meta(movie));
        meta.getStyleClass().add("card-meta");
        meta.setWrapText(true);

        Label overview = new Label(movie.overview() == null || movie.overview().isBlank()
                ? "Sin sinopsis disponible." : movie.overview());
        overview.getStyleClass().add("card-text");
        overview.setWrapText(true);

        getChildren().addAll(title, meta, overview);
    }

    static String meta(Movie m) {
        StringBuilder sb = new StringBuilder();
        if (m.releaseYear() > 0) sb.append(m.releaseYear());
        if (!m.genres().isEmpty()) {
            if (sb.length() > 0) sb.append("  •  ");
            sb.append(String.join(", ", m.genres()));
        }
        if (sb.length() > 0) sb.append("  •  ");
        sb.append(String.format(Locale.ROOT, "★ %.1f", m.rating()));
        return sb.toString();
    }
}
