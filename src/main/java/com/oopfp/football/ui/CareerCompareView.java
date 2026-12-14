package com.oopfp.football.ui;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.service.career.CareerAlignment;
import com.oopfp.football.service.career.CareerComparison;
import com.oopfp.football.service.career.CareerPoint;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/** UC5: two players of the comparison, lined up by season or by age. */
public class CareerCompareView implements View {

    public static final String TITLE = "Careers";

    /** The user's choice: two different players and an alignment. */
    public record Choice(PlayerSeason a, PlayerSeason b, CareerAlignment alignment) { }

    private final Label heading = Controls.heading("Compare careers");
    private final Label info = Controls.muted("Add at least 2 players to the comparison.");
    private final ComboBox<PlayerSeason> first = Controls.combo(List.of(), CareerCompareView::name);
    private final ComboBox<PlayerSeason> second = Controls.combo(List.of(), CareerCompareView::name);
    private final ComboBox<CareerAlignment> alignment = Controls.combo(Arrays.asList(CareerAlignment.values()),
            a -> "by " + a.label().toLowerCase());
    private final TableView<CareerComparison.Row> table = new TableView<>();
    private final VBox root = new VBox(10);
    private boolean updating;
    private Consumer<Choice> onChoice = c -> { };

    public CareerCompareView() {
        alignment.setValue(CareerAlignment.BY_AGE);
        for (ComboBox<?> c : List.of(first, second, alignment)) {
            c.valueProperty().addListener((o, a, b) -> fire());
        }
        first.setPrefWidth(240);
        second.setPrefWidth(240);
        table.setPlaceholder(new Label("Pick two players"));
        VBox.setVgrow(table, Priority.ALWAYS);
        HBox row = new HBox(10, first, new Label("vs"), second, alignment);
        row.setAlignment(Pos.CENTER_LEFT);
        root.setPadding(new Insets(14));
        root.getChildren().addAll(heading, row, info, table);
    }

    public void setOnChoice(Consumer<Choice> h) { onChoice = h; }

    /** The comparison changed: offer its players, keep the old pair when both are still there. */
    public void showPlayers(List<PlayerSeason> players) {
        updating = true;
        try {
            PlayerSeason a = first.getValue(), b = second.getValue();
            first.getItems().setAll(players);
            second.getItems().setAll(players);
            first.setValue(players.contains(a) ? a : players.isEmpty() ? null : players.get(0));
            second.setValue(players.contains(b) && b != first.getValue() ? b
                    : players.size() > 1 ? players.get(1) : null);
        } finally {
            updating = false;
        }
        if (players.size() < 2) {
            table.getColumns().clear();
            table.getItems().clear();
            info.setText("Add at least 2 players to the comparison.");
        } else {
            fire();
        }
    }

    public void render(CareerComparison cc) {
        table.getColumns().clear();
        table.getColumns().add(Controls.column(cc.alignment().label(), 80, false, CareerComparison.Row::label));
        table.getColumns().add(side(cc.a().getName(), CareerComparison.Row::a));
        table.getColumns().add(side(cc.b().getName(), CareerComparison.Row::b));
        table.getItems().setAll(cc.rows());
        info.setText(cc.a().getName() + " vs " + cc.b().getName() + ", lined up by "
                + cc.alignment().label().toLowerCase() + ". An empty side means no league season there.");
    }

    public void showMessage(String text) {
        info.setText(text);
    }

    private void fire() {
        if (updating || first.getValue() == null || second.getValue() == null) {
            return;
        }
        if (first.getValue().getPlayer() == second.getValue().getPlayer()) {
            info.setText("Pick two different players.");
            return;
        }
        onChoice.accept(new Choice(first.getValue(), second.getValue(), alignment.getValue()));
    }

    private static String name(PlayerSeason ps) {
        return ps.getPlayer().getName() + " (" + ps.getSeason().label() + ")";
    }

    private static TableColumn<CareerComparison.Row, String> side(String name,
                                                                  Function<CareerComparison.Row, Optional<CareerPoint>> pick) {
        TableColumn<CareerComparison.Row, String> group = new TableColumn<>(name);
        group.getColumns().addAll(List.of(
                Controls.column("Club", 150, false, r -> pick.apply(r).map(p -> String.join(", ", p.clubs())).orElse("")),
                Controls.column("Min", 55, true, r -> pick.apply(r).map(p -> String.valueOf(p.minutes())).orElse("")),
                Controls.column("G", 40, true, r -> pick.apply(r).map(p -> String.valueOf(p.goals())).orElse("")),
                Controls.column("A", 40, true, r -> pick.apply(r).map(p -> String.valueOf(p.assists())).orElse("")),
                Controls.column("G+A /90", 70, true, r -> pick.apply(r).map(p -> Formats.xg(p.goalsAndAssistsPer90()))
                        .orElse("")),
                Controls.column("npxG", 60, true, r -> pick.apply(r).flatMap(p -> p.npXg().isPresent()
                        ? Optional.of(Formats.one(p.npXg().getAsDouble()) + (p.npXgEstimated() ? " ≈" : ""))
                        : Optional.empty()).orElse(""))));
        return group;
    }

    @Override
    public String title() {
        return TITLE;
    }

    @Override
    public Parent root() {
        return root;
    }
}
