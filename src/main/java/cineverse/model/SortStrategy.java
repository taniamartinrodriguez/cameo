package cineverse.model;

import java.util.Comparator;

@FunctionalInterface
public interface SortStrategy {
    Comparator<Movie> comparator();
}
