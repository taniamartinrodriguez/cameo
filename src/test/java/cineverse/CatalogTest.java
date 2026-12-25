package cineverse;

import cineverse.model.*;
import cineverse.controller.CatalogController;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class CatalogTest {
    public static void main(String[] args) {
        Movie a = new Movie(1,"Alba",2020,"Drama",9.0,"");
        Movie b = new Movie(2,"Bruma",2024,"Misterio",8.0,"");
        CatalogModel model = new CatalogModel(List.of(a,b));
        CatalogController controller = new CatalogController(model);
        AtomicInteger events = new AtomicInteger(); model.addListener(e -> events.incrementAndGet());
        check(model.visibleMovies().equals(List.of(a,b)), "orden inicial");
        controller.search("BRU"); check(model.visibleMovies().equals(List.of(b)), "búsqueda");
        controller.search(""); controller.sort(SortOption.RECENT); check(model.visibleMovies().equals(List.of(b,a)), "estrategia reciente");
        controller.sort(SortOption.TITLE); check(model.visibleMovies().equals(List.of(a,b)), "estrategia título");
        controller.toggleSaved(2); controller.showSaved(true); check(model.visibleMovies().equals(List.of(b)), "mi lista");
        controller.toggleSaved(2); check(model.visibleMovies().isEmpty(), "retirar");
        check(events.get()==7,"observador");
        System.out.println("OK — 7 comprobaciones: búsqueda, estrategias, lista y observador.");
    }
    private static void check(boolean passed, String name) {
        if (!passed) throw new AssertionError(name);
    }
}
