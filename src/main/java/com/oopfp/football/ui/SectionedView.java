package com.oopfp.football.ui;

import javafx.scene.Parent;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A page made of sections (the composite of {@link View}). A section that loads lazily is told it is visible
 * only while its page is open and the section is the selected one.
 */
public class SectionedView implements View {

    private final String title;
    private final TabPane sections = new TabPane();
    private final Map<String, Tab> tabs = new LinkedHashMap<>();
    private final Map<Tab, Consumer<Boolean>> listeners = new HashMap<>();
    private boolean pageVisible;

    public SectionedView(String title) {
        this.title = title;
        sections.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        sections.getStyleClass().add("sections");
        sections.getSelectionModel().selectedItemProperty().addListener((o, old, now) -> {
            if (!pageVisible) {
                return;
            }
            tell(old, false);
            tell(now, true);
        });
    }

    public SectionedView add(View v) {
        Tab tab = new Tab(v.title(), v.root());
        tabs.put(v.title(), tab);
        sections.getTabs().add(tab);
        return this;
    }

    public SectionedView add(View v, Consumer<Boolean> onVisibility) {
        add(v);
        listeners.put(tabs.get(v.title()), onVisibility);
        return this;
    }

    @Override
    public void onVisibilityChanged(boolean visible) {
        if (visible == pageVisible) {
            return;
        }
        pageVisible = visible;
        tell(sections.getSelectionModel().getSelectedItem(), visible);
    }

    @Override
    public void showSection(String sectionTitle) {
        Tab t = tabs.get(sectionTitle);
        if (t == null) {
            throw new IllegalArgumentException("no section " + sectionTitle);
        }
        sections.getSelectionModel().select(t);
    }

    @Override
    public List<String> sectionTitles() {
        return new ArrayList<>(tabs.keySet());
    }

    public String selectedSection() {
        Tab t = sections.getSelectionModel().getSelectedItem();
        return t == null ? null : t.getText();
    }

    private void tell(Tab tab, boolean visible) {
        if (tab != null && listeners.containsKey(tab)) {
            listeners.get(tab).accept(visible);
        }
    }

    @Override
    public String title() {
        return title;
    }

    @Override
    public Parent root() {
        return sections;
    }
}
