package com.oopfp.football.ui;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Role;
import com.oopfp.football.model.Season;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/** Setting S2: the player filter controls, used by the Top list and the Scatter sections. */
public class PlayerFilterPanel extends GridPane {

    public static final int FIRST_SEASON = 2015;
    public static final int LAST_SEASON = 2025;

    private final ComboBox<Optional<Season>> season;
    private final ComboBox<Optional<Competition>> competition = Controls.anyCombo(
            Arrays.asList(Competition.values()), Competition::label);
    private final ComboBox<Optional<Role>> role = Controls.anyCombo(Arrays.asList(Role.values()), Role::label);
    private final Spinner<Integer> minMinutes = new Spinner<>(0, 4000, 900, 90);
    private final TextField club = new TextField();
    private final CheckBox useMaxAge = new CheckBox("Max age");
    private final Spinner<Integer> maxAge = new Spinner<>(16, 45, 23, 1);
    private final CheckBox qualified = new CheckBox("Qualified only");
    private final CheckBox eventOnly = new CheckBox("Event-data seasons only");

    public PlayerFilterPanel() {
        setHgap(10);
        setVgap(8);
        List<Season> seasons = new ArrayList<>();
        for (int y = LAST_SEASON; y >= FIRST_SEASON; y--) {
            seasons.add(Season.of(y));
        }
        season = Controls.anyCombo(seasons, Season::label);
        minMinutes.setEditable(true);
        minMinutes.setPrefWidth(90);
        maxAge.setPrefWidth(70);
        maxAge.disableProperty().bind(useMaxAge.selectedProperty().not());
        club.setPromptText("any club");
        club.setPrefColumnCount(10);
        setAlignment(Pos.TOP_LEFT);
        season.setMaxWidth(Double.MAX_VALUE);
        competition.setMaxWidth(Double.MAX_VALUE);
        role.setMaxWidth(Double.MAX_VALUE);
        int r = 0;
        addRow(r++, new Label("Season"), season);
        addRow(r++, new Label("Competition"), competition);
        addRow(r++, new Label("Role"), role);
        addRow(r++, new Label("Min minutes"), minMinutes);
        addRow(r++, new Label("Club"), club);
        HBox age = new HBox(8, useMaxAge, maxAge);
        age.setAlignment(Pos.CENTER_LEFT);
        add(age, 0, r++, 2, 1);
        add(qualified, 0, r++, 2, 1);
        add(eventOnly, 0, r, 2, 1);
    }

    public PlayerFilterChoice choice() {
        Integer min = minMinutes.getValue();
        return new PlayerFilterChoice(season.getValue(), competition.getValue(), role.getValue(),
                min == null ? 0 : min, club.getText(),
                useMaxAge.isSelected() ? OptionalInt.of(maxAge.getValue()) : OptionalInt.empty(),
                qualified.isSelected(), eventOnly.isSelected());
    }

    /** Sets the controls (default values of a screen, and scripted checks). */
    public void set(Season s, Competition c, Role r, int minutes) {
        season.setValue(Optional.ofNullable(s));
        competition.setValue(Optional.ofNullable(c));
        role.setValue(Optional.ofNullable(r));
        minMinutes.getValueFactory().setValue(minutes);
    }

    public void setQualifiedOnly(boolean on) {
        qualified.setSelected(on);
    }

    public void setMaxAge(Integer age) {
        useMaxAge.setSelected(age != null);
        if (age != null) {
            maxAge.getValueFactory().setValue(age);
        }
    }
}
