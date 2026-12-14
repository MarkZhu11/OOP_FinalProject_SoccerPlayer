package com.oopfp.football.ui;

import javafx.scene.Parent;

import java.util.List;

/**
 * A screen the navigator can show. A single screen and a page made of sections ({@link SectionedView}) share
 * this interface, so the navigator treats both the same way.
 */
public interface View {

    String title();

    Parent root();

    /** Titles of the sections inside this view; a single screen has none. */
    default List<String> sectionTitles() {
        return List.of();
    }

    /** Selects one of {@link #sectionTitles()}. */
    default void showSection(String sectionTitle) {
        throw new IllegalArgumentException("no section " + sectionTitle);
    }

    /** Called when the view's tab is opened (true) or left (false). */
    default void onVisibilityChanged(boolean visible) {
    }
}
