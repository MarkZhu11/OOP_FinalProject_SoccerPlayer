package com.oopfp.football.ui;

import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.service.ComparisonResult;
import com.oopfp.football.service.ComparisonRow;
import com.oopfp.football.service.scale.ScaleStrategy;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * UC4: the comparison table; redraws on every change of the session and highlights the best value of each
 * row (style class "best").
 */
public class CompareTableView implements View, ComparisonListener {

    public static final String TITLE = "Table";

    private final FootballAnalytics analytics;
    private final ComboBox<ScaleStrategy> scale = new ComboBox<>();
    private final CheckBox hideEmpty = new CheckBox("Hide rows with no data");
    private final Button export = new Button("Export CSV");
    private final Label message = new Label();
    private Consumer<ComparisonResult> onExport = r -> { };
    private final FlowPane playersBar = new FlowPane(8, 8);
    private final Label emptyState = new Label("Add at least 2 players");
    private final TableView<ComparisonRow> table = new TableView<>();
    private final VBox root = new VBox(10);
    private CompareController controller;
    private ComparisonResult last;
    private boolean updating;

    public CompareTableView(FootballAnalytics analytics, List<ScaleStrategy> scales) {
        this.analytics = Objects.requireNonNull(analytics);
        scale.getItems().setAll(scales);
        scale.setCellFactory(lv -> scaleCell());
        scale.setButtonCell(scaleCell());
        scale.valueProperty().addListener((o, old, s) -> {
            if (!updating && s != null && controller != null) {
                controller.onScaleSelected(s);
            }
        });
        hideEmpty.setSelected(true);
        hideEmpty.selectedProperty().addListener((o, old, v) -> {
            if (last != null) {
                render(last);
            }
        });
        emptyState.getStyleClass().add("empty-state");
        table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("No statistics"));
        VBox.setVgrow(table, Priority.ALWAYS);
        export.setDisable(true);
        export.setOnAction(e -> {
            if (last != null) {
                onExport.accept(last);
            }
        });
        message.getStyleClass().add("message");
        HBox top = new HBox(10, new Label("Scale"), scale, hideEmpty, export, message);
        top.setAlignment(Pos.CENTER_LEFT);
        root.setPadding(new Insets(14));
        root.getChildren().addAll(top, playersBar, emptyState, table);
        showEmptyState("Add at least 2 players: open a profile and click \"Add to comparison\"");
    }

    /** S4: the Export button hands the shown comparison to this handler. */
    public void setOnExport(Consumer<ComparisonResult> h) {
        onExport = h;
    }

    public void showMessage(String text) {
        message.setText(text);
    }

    public void setController(CompareController controller) {
        this.controller = controller;
    }

    @Override
    public void onComparisonChanged(ComparisonSession session) {
        updating = true;
        try {
            scale.setValue(session.getScale());
        } finally {
            updating = false;
        }
        playersBar.getChildren().clear();
        for (PlayerSeason ps : session.getPlayers()) {
            Button remove = new Button("✕");
            remove.getStyleClass().add("chip-remove");
            remove.setOnAction(e -> controller.removePlayer(ps));
            HBox chip = new HBox(6, new Label(ps.getPlayer().getName()), seasonChoice(ps), remove);
            chip.setAlignment(Pos.CENTER_LEFT);
            chip.getStyleClass().add("chip");
            playersBar.getChildren().add(chip);
        }
        if (session.getPlayers().size() < FootballAnalytics.MIN_COMPARED_PLAYERS) {
            showEmptyState("Add at least 2 players (" + session.getPlayers().size() + "/"
                    + ComparisonSession.MAX_PLAYERS + ")");
        } else {
            render(analytics.compare(session.getPlayers(), session.getScale()));
        }
    }

    /** The comparison is of players; this box picks which of the player's seasons is shown (newest first). */
    private ComboBox<PlayerSeason> seasonChoice(PlayerSeason shown) {
        ComboBox<PlayerSeason> box = new ComboBox<>();
        box.getStyleClass().add("season-choice");
        List<PlayerSeason> seasons = new ArrayList<>(shown.getPlayer().getSeasons());
        seasons.sort(Comparator.comparing((PlayerSeason s) -> s.getSeason().startYear()).reversed());
        box.getItems().setAll(seasons);
        box.setCellFactory(lv -> seasonCell());
        box.setButtonCell(seasonCell());
        box.setValue(shown);
        box.valueProperty().addListener((o, old, ps) -> {
            if (ps != null && ps != shown && controller != null) {
                controller.changeSeason(ps);
            }
        });
        return box;
    }

    private static ListCell<PlayerSeason> seasonCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(PlayerSeason ps, boolean empty) {
                super.updateItem(ps, empty);
                setText(empty || ps == null ? null : ps.getSeason().label() + " · " + ps.getCompetition().label()
                        + (ps.hasEventData() ? "" : " (basic)"));
            }
        };
    }

    /** For scripted checks: show another season of the player at this position. */
    void chooseSeason(int position, int startYear) {
        HBox chip = (HBox) playersBar.getChildren().get(position);
        @SuppressWarnings("unchecked")
        ComboBox<PlayerSeason> box = (ComboBox<PlayerSeason>) chip.getChildren().get(1);
        box.getItems().stream().filter(s -> s.getSeason().startYear() == startYear).findFirst().ifPresent(box::setValue);
    }

    public void render(ComparisonResult r) {
        last = r;
        export.setDisable(false);
        emptyState.setVisible(false);
        emptyState.setManaged(false);
        table.setVisible(true);
        table.setManaged(true);
        table.getColumns().clear();

        TableColumn<ComparisonRow, String> statCol = new TableColumn<>("Statistic (" + r.scaleName() + ")");
        statCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().stat().getLabel()));
        statCol.setPrefWidth(200);
        statCol.setSortable(false);
        table.getColumns().add(statCol);

        List<PlayerSeason> players = r.players();
        for (int i = 0; i < players.size(); i++) {
            final int col = i;
            TableColumn<ComparisonRow, ComparisonRow> c = new TableColumn<>();
            PlayerSeason ps = players.get(i);
            // name, then the playing time the totals are based on (competition is on the chip above the table)
            Label header = new Label(ps.getPlayer().getName() + "\n" + ps.getSeason().label() + " · "
                    + String.format("%,d min", ps.getMinutes()));
            header.setTooltip(new Tooltip(ps.getClub() + " · " + ps.getCompetition().label()
                    + " · " + ps.getRole().label()
                    + " · " + String.format("%,d min (%d apps)", ps.getMinutes(), ps.getApps())));
            header.setWrapText(true);
            c.setGraphic(header);
            c.setSortable(false);
            c.setPrefWidth(190);
            c.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(cd.getValue()));
            c.setCellFactory(tc -> new TableCell<>() {
                @Override
                protected void updateItem(ComparisonRow row, boolean empty) {
                    super.updateItem(row, empty);
                    getStyleClass().removeAll("best", "na");
                    if (empty || row == null) {
                        setText(null);
                        setTooltip(null);
                        return;
                    }
                    var origin = players.get(col).origin(row.stat());
                    var value = row.values().get(col);
                    setText((value.isPresent() && origin.estimated() ? "≈ " : "") + Formats.value(value));
                    setTooltip(origin.label().isEmpty() ? null : new Tooltip(origin.label()));
                    setAlignment(Pos.CENTER_RIGHT);
                    if (row.isBest(col)) {
                        getStyleClass().add("best");
                    } else if (row.values().get(col).isEmpty()) {
                        getStyleClass().add("na");
                    }
                }
            });
            table.getColumns().add(c);
        }
        table.getItems().setAll(r.rows().stream()
                .filter(row -> !hideEmpty.isSelected() || row.bestIndex() >= 0)
                .toList());
    }

    public void showEmptyState(String text) {
        last = null;
        export.setDisable(true);
        emptyState.setText(text);
        emptyState.setVisible(true);
        emptyState.setManaged(true);
        table.setVisible(false);
        table.setManaged(false);
    }

    /** For scripted checks. */
    public void chooseScale(String scaleName) {
        scale.getItems().stream().filter(s -> s.name().equals(scaleName)).findFirst().ifPresent(scale::setValue);
    }

    private static ListCell<ScaleStrategy> scaleCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(ScaleStrategy s, boolean empty) {
                super.updateItem(s, empty);
                setText(empty || s == null ? null : s.name());
            }
        };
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
