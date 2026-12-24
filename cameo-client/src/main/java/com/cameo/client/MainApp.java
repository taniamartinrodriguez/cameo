package com.cameo.client;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.stage.Stage;

/** Punto de entrada mínimo de la UI JavaFX. La lógica de negocio vive en el servidor. */
public class MainApp extends Application {
    @Override
    public void start(Stage stage) {
        stage.setTitle("CAMEO");
        stage.setScene(new Scene(new Label("CAMEO"), 400, 300));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
