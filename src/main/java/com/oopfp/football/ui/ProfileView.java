package com.oopfp.football.ui;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatCategory;
import com.oopfp.football.service.PlayerProfile;
import com.oopfp.football.service.StatValue;
import com.oopfp.football.service.scale.ScaleStrategy;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** UC7: one player-season's information and statistics. */
public class ProfileView implements View {

    public static final String TITLE = "Overview";

    private final Label name = new Label("Search a player at the top, or open one from a ranking");
    private final Label info = new Label();
    private final ComboBox<PlayerSeason> season = new ComboBox<>();
    private final ComboBox<ScaleStrategy> scale = new ComboBox<>();
    private final Button addButton = new Button("Add to comparison");
    private final Button similarButton = new Button("Find similar players");
    private final Button shortlistButton = new Button("Add to shortlist");
    private final Label similarReason = new Label();
    private final Label message = new Label();
    private final FlowPane groups = new FlowPane(12, 12);
    private final Label basicNote = new Label();
    private final VBox content = new VBox(10);
    private final ScrollPane root = new ScrollPane(content);
    private PlayerSeason shown;
    private boolean updating;

    private Consumer<PlayerSeason> onSeasonChanged = s -> { };
    private Consumer<ScaleStrategy> onScaleSelected = s -> { };
    private Consumer<PlayerSeason> onAddToComparison = s -> { };
    private Consumer<PlayerSeason> onFindSimilar = s -> { };
    private Consumer<PlayerSeason> onAddToShortlist = s -> { };

    public ProfileView(List<ScaleStrategy> scales) {
        name.getStyleClass().add("heading");
        info.getStyleClass().add("muted");
        info.setWrapText(true);
        season.setCellFactory(lv -> seasonCell());
        season.setButtonCell(seasonCell());
        season.valueProperty().addListener((o, old, ps) -> {
            if (!updating && ps != null) {
                onSeasonChanged.accept(ps);
            }
        });
        scale.getItems().setAll(scales);
        scale.setCellFactory(lv -> scaleCell());
        scale.setButtonCell(scaleCell());
        scale.getSelectionModel().selectFirst();
        scale.valueProperty().addListener((o, old, s) -> {
            if (!updating && s != null) {
                onScaleSelected.accept(s);
            }
        });
        addButton.setOnAction(e -> onAddToComparison.accept(shown));
        similarButton.setOnAction(e -> onFindSimilar.accept(shown));
        shortlistButton.setOnAction(e -> onAddToShortlist.accept(shown));
        // a disabled button shows no tooltip in JavaFX, so the wrapper carries it and a label repeats it
        StackPane similarWrap = new StackPane(similarButton);
        similarReason.getStyleClass().add("muted");
        message.getStyleClass().add("message");

        HBox controls = new HBox(10, new Label("Season"), season, new Label("Scale"), scale);
        controls.setAlignment(Pos.CENTER_LEFT);
        HBox actions = new HBox(10, addButton, shortlistButton, similarWrap, similarReason, message);
        actions.setAlignment(Pos.CENTER_LEFT);
        groups.setRowValignment(VPos.TOP);
        groups.setAlignment(Pos.TOP_LEFT);
        content.setPadding(new Insets(14));
        basicNote.getStyleClass().add("note");
        basicNote.setWrapText(true);
        basicNote.setManaged(false);
        basicNote.setVisible(false);
        content.getChildren().addAll(name, info, controls, actions, basicNote, groups);
        root.setFitToWidth(true);
        setActionsEnabled(false);
        Tooltip.install(similarWrap, new Tooltip("Similar players need a qualified season with event data"));
    }

    public void setOnSeasonChanged(Consumer<PlayerSeason> h) { onSeasonChanged = h; }
    public void setOnScaleSelected(Consumer<ScaleStrategy> h) { onScaleSelected = h; }
    public void setOnAddToComparison(Consumer<PlayerSeason> h) { onAddToComparison = h; }
    public void setOnFindSimilar(Consumer<PlayerSeason> h) { onFindSimilar = h; }
    public void setOnAddToShortlist(Consumer<PlayerSeason> h) { onAddToShortlist = h; }

    /**
     * @param similarDisabledReason why UC9 is unavailable for this season, or null when it is available
     */
    public void render(PlayerProfile p, ScaleStrategy currentScale, String similarDisabledReason) {
        PlayerSeason ps = p.season();
        shown = ps;
        updating = true;
        try {
            season.getItems().setAll(ps.getPlayer().getSeasons());
            season.setValue(ps);
            scale.setValue(currentScale);
        } finally {
            updating = false;
        }
        name.setText(ps.getPlayer().getName());
        info.setText(String.join("   ·   ",
                ps.getClub().isEmpty() ? Formats.NA : ps.getClub(),
                ps.getCompetition().label(),
                ps.getRole().label(),
                "age " + Formats.age(ps.getAge()),
                Formats.height(ps.getPlayer().getHeightCm()),
                ps.getMinutes() + " min (" + ps.getApps() + " apps, " + ps.getStarts() + " starts)",
                "value " + Formats.money(ps.getMarketValueEur()),
                ps.getStatsLevel().label()));
        setActionsEnabled(true);
        similarButton.setDisable(similarDisabledReason != null);
        similarReason.setText(similarDisabledReason == null ? "" : similarDisabledReason);
        message.setText("");

        // a season with basic data only would be a wall of "n/a": show only the values it has (UC7, 1a)
        boolean basic = !ps.hasEventData();
        basicNote.setVisible(basic);
        basicNote.setManaged(basic);
        if (basic) {
            List<String> detailed = ps.getPlayer().getSeasons().stream().filter(PlayerSeason::hasEventData)
                    .map(Formats::seasonChoice).distinct().toList();
            basicNote.setText("Detailed statistics (shots, xG, passes, dribbles ...) are not available for this season. "
                    + (detailed.isEmpty() ? "" : "Seasons with detailed statistics: " + String.join("; ", detailed) + "."));
        }
        groups.getChildren().clear();
        for (Map.Entry<StatCategory, List<StatValue>> g : p.groups().entrySet()) {
            List<StatValue> values = basic
                    ? g.getValue().stream().filter(v -> v.value().isPresent()).toList() : g.getValue();
            if (!values.isEmpty()) {
                groups.getChildren().add(group(ps, g.getKey(), values, p.scaleName()));
            }
        }
    }

    public void showMessage(String text) {
        message.setText(text);
    }

    private TitledPane group(PlayerSeason ps, StatCategory category, List<StatValue> values, String scaleName) {
        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(4);
        ColumnConstraints labelCol = new ColumnConstraints();
        labelCol.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labelCol, new ColumnConstraints(70));
        int row = 0;
        for (StatValue v : values) {
            Label label = new Label(v.stat().getLabel());
            String source = ps.origin(v.stat()).label();
            Tooltip.install(label, new Tooltip(v.stat().getDescription() + (source.isEmpty() ? "" : "\n" + source)));
            Label value = new Label((v.value().isPresent() && ps.origin(v.stat()).estimated() ? "≈ " : "")
                    + Formats.value(v.value()));
            if (v.value().isEmpty()) {
                value.getStyleClass().add("muted");
            }
            value.setMaxWidth(Double.MAX_VALUE);
            value.setAlignment(Pos.CENTER_RIGHT);
            grid.add(label, 0, row);
            grid.add(value, 1, row);
            row++;
        }
        TitledPane pane = new TitledPane(category.label() + "  (" + scaleName + ")", grid);
        pane.setCollapsible(false);
        pane.setPrefWidth(300);
        return pane;
    }

    private void setActionsEnabled(boolean on) {
        addButton.setDisable(!on);
        shortlistButton.setDisable(!on);
        similarButton.setDisable(!on);
        season.setDisable(!on);
    }

    private static ListCell<PlayerSeason> seasonCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(PlayerSeason ps, boolean empty) {
                super.updateItem(ps, empty);
                setText(empty || ps == null ? null : Formats.seasonChoice(ps));
            }
        };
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

    /** For scripted checks. */
    public void chooseScale(String scaleName) {
        scale.getItems().stream().filter(s -> s.name().equals(scaleName)).findFirst().ifPresent(scale::setValue);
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
