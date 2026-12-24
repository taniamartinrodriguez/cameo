package com.cameo.client;

import com.cameo.client.ui.Navigator;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/** Punto de entrada de la UI. Toda la lógica de negocio vive en el servidor. */
public class MainApp extends Application {
    static final double WIDTH = 1000;
    static final double HEIGHT = 680;

    private Navigator navigator;

    @Override
    public void start(Stage stage) {
        Scene scene = new Scene(new StackPane(), WIDTH, HEIGHT);
        scene.getStylesheets().add(MainApp.class.getResource("/styles.css").toExternalForm());

        navigator = new Navigator(scene);
        navigator.showLobby(null);

        stage.setTitle("CAMEO");
        stage.setMinWidth(WIDTH);
        stage.setMinHeight(HEIGHT);
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        if (navigator != null) {
            navigator.shutdown();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
