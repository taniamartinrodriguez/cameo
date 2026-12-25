package cineverse;

import cineverse.model.*;
import cineverse.controller.CatalogController;
import cineverse.view.MainView;
import javax.swing.*;
import java.util.List;

public final class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            CatalogModel model = new CatalogModel(List.of(
                new Movie(1,"El último fotograma",2024,"Misterio",8.7,"Un proyeccionista descubre una pista oculta en una bobina perdida."),
                new Movie(2,"Mar de neón",2022,"Ciencia ficción",7.9,"Una ciudad costera vive una noche que parece no terminar."),
                new Movie(3,"Entre bambalinas",2025,"Drama",8.3,"Una joven directora prepara su primera gran obra."),
                new Movie(4,"La estación dorada",2021,"Aventura",7.5,"Dos desconocidos emprenden un viaje en un tren olvidado.")
            ));
            new MainView(model, new CatalogController(model)).setVisible(true);
        });
    }
}
