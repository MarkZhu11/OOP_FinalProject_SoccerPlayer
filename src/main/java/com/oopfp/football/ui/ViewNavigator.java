package com.oopfp.football.ui;

import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Shows the registered views as tabs. {@link #show(String)} also finds a section inside a page, so callers do not
 * need to know on which page a screen lives.
 */
public class ViewNavigator {

    private final TabPane tabs = new TabPane();
    private final Map<String, Tab> views = new LinkedHashMap<>();
    private final Map<Tab, Consumer<Boolean>> visibilityListeners = new HashMap<>();
    private final Map<String, View> sectionOwners = new HashMap<>();

    public ViewNavigator() {
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getSelectionModel().selectedItemProperty().addListener((o, old, now) -> {
            if (old != null && visibilityListeners.containsKey(old)) {
                visibilityListeners.get(old).accept(false);
            }
            if (now != null && visibilityListeners.containsKey(now)) {
                visibilityListeners.get(now).accept(true);
            }
        });
    }

    public void register(View v) {
        Tab tab = new Tab(v.title(), v.root());
        views.put(v.title(), tab);
        tabs.getTabs().add(tab);
        v.sectionTitles().forEach(t -> sectionOwners.put(t, v));
        visibilityListeners.put(tab, v::onVisibilityChanged);
    }

    /** Registers a view and tells {@code onVisibility} each time its tab is selected (true) or left (false). */
    public void register(View v, Consumer<Boolean> onVisibility) {
        register(v);
        visibilityListeners.put(views.get(v.title()), onVisibility);
    }

    /** Selects a page, or the page that holds the section with this title and then that section. */
    public void show(String title) {
        Tab tab = views.get(title);
        if (tab != null) {
            tabs.getSelectionModel().select(tab);
            return;
        }
        View page = sectionOwners.get(title);
        if (page == null) {
            throw new IllegalArgumentException("no view " + title);
        }
        tabs.getSelectionModel().select(views.get(page.title()));
        page.showSection(title);
    }

    /** Title of the page whose tab is selected. */
    public String selectedTitle() {
        Tab t = tabs.getSelectionModel().getSelectedItem();
        return t == null ? null : t.getText();
    }

    public TabPane node() {
        return tabs;
    }
}
