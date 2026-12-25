package cineverse.model;

import java.util.Comparator;

public enum SortOption implements SortStrategy {
    RATING("Mejor valoradas", Comparator.comparingDouble(Movie::rating).reversed()),
    RECENT("Más recientes", Comparator.comparingInt(Movie::year).reversed()),
    TITLE("Título A-Z", Comparator.comparing(Movie::title, String.CASE_INSENSITIVE_ORDER));
    private final String label;
    private final Comparator<Movie> comparator;
    SortOption(String label, Comparator<Movie> comparator) {
        this.label = label; this.comparator = comparator;
    }
    public Comparator<Movie> comparator() { return comparator; }
    public String toString() { return label; }
}
