package com.oopfp.football.ui;

import com.oopfp.football.model.shot.ShotOutcome;
import javafx.scene.paint.Color;

import java.util.List;

/**
 * The colour themes (setting S5). The CSS file colours the controls; this enum colours the canvases (radar,
 * shot map) that CSS cannot reach.
 */
public enum Theme {

    /** Risograph on paper: soft pink and mint inks. */
    LIGHT("Light", "", List.of("#3f9c80", "#d9738f", "#4a5a8c", "#c99a3e"),
            "#d8cfc0", "#2e3248", "#6c6f84", "#fbf8f2", "#2e3248",
            "#3f9c80", "#4a5a8c", "#a8a6b3", "#e48aa3"),
    /** Risograph on dark paper: blue-grey and grey-red inks. */
    DARK("Dark", "dark", List.of("#9fb2c9", "#d38a85", "#8fc7ae", "#d8c08a"),
            "#4c5668", "#e9e4da", "#a3abb9", "#343c4c", "#8e9aae",
            "#8fc7ae", "#9fb2c9", "#7b8496", "#d38a85");

    private final String label;
    private final String styleClass;
    private final List<Color> series;
    private final Color grid, text, mutedText, pitchField, pitchLine;
    private final Color goal, saved, blocked, offTarget;

    Theme(String label, String styleClass, List<String> series, String grid, String text, String mutedText,
          String pitchField, String pitchLine, String goal, String saved, String blocked, String offTarget) {
        this.label = label;
        this.styleClass = styleClass;
        this.series = series.stream().map(Color::web).toList();
        this.grid = Color.web(grid);
        this.text = Color.web(text);
        this.mutedText = Color.web(mutedText);
        this.pitchField = Color.web(pitchField);
        this.pitchLine = Color.web(pitchLine);
        this.goal = Color.web(goal);
        this.saved = Color.web(saved);
        this.blocked = Color.web(blocked);
        this.offTarget = Color.web(offTarget);
    }

    public String label() { return label; }

    /** Style class put on the scene root; empty for the default (light) theme. */
    public String styleClass() { return styleClass; }

    /** Colour of the i-th player in a chart (wraps after 4). */
    public Color series(int i) { return series.get(Math.floorMod(i, series.size())); }

    public int seriesCount() { return series.size(); }

    public Color grid() { return grid; }

    public Color text() { return text; }

    public Color mutedText() { return mutedText; }

    public Color pitchField() { return pitchField; }

    public Color pitchLine() { return pitchLine; }

    /** Colour of a shot dot by outcome. */
    public Color outcome(ShotOutcome o) {
        return switch (o) {
            case GOAL -> goal;
            case SAVED -> saved;
            case BLOCKED -> blocked;
            case OFF_TARGET -> offTarget;
            case OTHER -> mutedText;
        };
    }

    /** The other theme; what the light/dark button switches to. */
    public Theme next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
