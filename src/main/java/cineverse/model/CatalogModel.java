package cineverse.model;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.*;

public final class CatalogModel {
    private final List<Movie> movies;
    private final Set<Integer> saved = new HashSet<>();
    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private String query = "";
    private SortStrategy sort = SortOption.RATING;
    private boolean savedOnly;
    public CatalogModel(List<Movie> movies) { this.movies = List.copyOf(movies); }
    public void addListener(PropertyChangeListener listener) { changes.addPropertyChangeListener("catalog", listener); }
    private void changed() { changes.firePropertyChange("catalog", null, null); }
    public void setQuery(String value) { query = value.strip().toLowerCase(Locale.ROOT); changed(); }
    public void setSort(SortStrategy strategy) { sort = Objects.requireNonNull(strategy); changed(); }
    public void setSavedOnly(boolean value) { savedOnly = value; changed(); }
    public boolean isSaved(int id) { return saved.contains(id); }
    public int savedCount() { return saved.size(); }
    public void toggleSaved(int id) {
        if (movies.stream().noneMatch(m -> m.id() == id)) return;
        if (!saved.remove(id)) saved.add(id);
        changed();
    }
    public List<Movie> visibleMovies() {
        return movies.stream().filter(m -> !savedOnly || saved.contains(m.id()))
            .filter(m -> m.title().toLowerCase(Locale.ROOT).contains(query))
            .sorted(sort.comparator()).toList();
    }
}
