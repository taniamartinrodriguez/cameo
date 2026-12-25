package cineverse.controller;

import cineverse.model.*;

public final class CatalogController {
    private final CatalogModel model;
    public CatalogController(CatalogModel model) { this.model = model; }
    public void search(String text) { model.setQuery(text); }
    public void sort(SortStrategy strategy) { model.setSort(strategy); }
    public void showSaved(boolean value) { model.setSavedOnly(value); }
    public void toggleSaved(int id) { model.toggleSaved(id); }
}
