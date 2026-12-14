package com.oopfp.football.ui;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatCategory;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.service.ranking.RankChange;
import com.oopfp.football.service.ranking.Ranking;
import com.oopfp.football.service.ranking.RankingEntry;
import com.oopfp.football.service.ranking.RatingWeights;
import com.oopfp.football.service.scale.ScaleStrategy;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * UC1 and UC2 with settings S1, S2 and S4: options on the left, the ranking on the right. Ticked rows can be
 * sent to the comparison (UC4).
 */
public class RankingsView implements View {

    public static final String TITLE = "Top list";

    public enum Mode { STATISTIC, RATING }

    private final RadioButton byStat = new RadioButton("By one statistic");
    private final RadioButton byRating = new RadioButton("By weighted rating");
    private final ComboBox<StatDefinition> stat;
    private final ComboBox<ScaleStrategy> scale;
    private final ComboBox<RatingWeights> preset;
    private final Map<StatCategory, Slider> sliders = new EnumMap<>(StatCategory.class);
    private final Map<StatCategory, Label> shares = new EnumMap<>(StatCategory.class);
    private final Label weightsName = new Label();
    private final PlayerFilterPanel filters = new PlayerFilterPanel();
    private final Spinner<Integer> limit = new Spinner<>(5, 500, 50, 5);
    private final Button rank = new Button("Rank");
    private final Label resultTitle = Controls.heading("Rankings");
    private final Label resultInfo = Controls.muted("Choose a statistic or a rating, set the filters, click Rank.");
    private final TableView<RankingEntry> table;
    private final TableColumn<RankingEntry, String> source;
    private StatDefinition rankedStat;
    private final Button open = new Button("Open profile");
    private final Button compare = new Button("Compare ticked");
    private final Set<PlayerSeason> ticked = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Button shortlist = new Button("Add to shortlist");
    private final Button export = new Button("Export CSV");
    private final Label message = Controls.message();
    private final ComboBox<RatingWeights> changesWith;
    private final Button showChanges = new Button("Show rank changes");
    private final Button exportChanges = new Button("Export CSV");
    private final Label changesInfo = Controls.muted("How each player's rank moves from the current weights to another preset.");
    private final TableView<RankChange> changes;
    private final BorderPane root = new BorderPane();
    private boolean updating;

    private Runnable onRank = () -> { };
    private Consumer<RatingWeights> onPresetSelected = w -> { };
    private BiConsumer<StatCategory, Double> onWeightChanged = (c, v) -> { };
    private Consumer<PlayerSeason> onOpen = ps -> { };
    private Consumer<List<PlayerSeason>> onCompareTicked = list -> { };
    private Consumer<PlayerSeason> onAddToShortlist = ps -> { };
    private Runnable onExport = () -> { };
    private Consumer<RatingWeights> onShowChanges = w -> { };
    private Runnable onExportChanges = () -> { };

    public RankingsView(List<StatDefinition> stats, List<ScaleStrategy> scales, List<RatingWeights> presets) {
        stat = Controls.combo(stats, d -> d.getLabel() + "  (" + d.getCategory().label() + ")");
        stat.setVisibleRowCount(16);
        scale = Controls.combo(scales, ScaleStrategy::name);
        preset = Controls.combo(presets, RatingWeights::name);
        changesWith = Controls.combo(presets, RatingWeights::name);
        if (presets.size() > 1) {
            changesWith.getSelectionModel().select(1);
        }
        ToggleGroup mode = new ToggleGroup();
        byStat.setToggleGroup(mode);
        byRating.setToggleGroup(mode);
        byRating.setSelected(true);
        preset.valueProperty().addListener((o, a, w) -> {
            if (!updating && w != null) {
                onPresetSelected.accept(w);
            }
        });

        GridPane weights = new GridPane();
        weights.setHgap(10);
        weights.setVgap(4);
        int r = 0;
        for (StatCategory c : RatingWeights.GROUPS) {
            Slider s = new Slider(RatingWeights.MIN, RatingWeights.MAX, RatingWeights.DEFAULT);
            s.setPrefWidth(120);
            s.setMinWidth(80);
            s.setMajorTickUnit(0.5);
            s.setSnapToTicks(false);
            s.setBlockIncrement(0.25);
            Label share = new Label();
            share.setMinWidth(Region.USE_PREF_SIZE);
            s.valueProperty().addListener((o, a, v) -> {
                if (!updating) {
                    onWeightChanged.accept(c, Math.round(v.doubleValue() * 4) / 4.0);
                }
            });
            sliders.put(c, s);
            shares.put(c, share);
            Label name = new Label(c.label());
            name.setMinWidth(Region.USE_PREF_SIZE);
            weights.addRow(r++, name, s, share);
        }
        stat.setMaxWidth(Double.MAX_VALUE);
        scale.setMaxWidth(Double.MAX_VALUE);
        preset.setMaxWidth(Double.MAX_VALUE);
        HBox scaleRow = new HBox(8, new Label("Scale"), scale);
        scaleRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(scale, Priority.ALWAYS);
        VBox statBox = new VBox(6, stat, scaleRow);
        statBox.setPadding(new Insets(0, 0, 0, 24));
        statBox.visibleProperty().bind(byStat.selectedProperty());
        statBox.managedProperty().bind(byStat.selectedProperty());
        Label weightsHelp = Controls.muted("Weight 0.5 – 3.0 per group. The rating is the weighted average of the "
                + "player's percentiles per group (0-100); qualified seasons with event data only.");
        weightsHelp.setWrapText(true);
        VBox ratingBox = new VBox(6, preset, weightsName, weights, weightsHelp);
        ratingBox.setPadding(new Insets(0, 0, 0, 24));
        ratingBox.visibleProperty().bind(byRating.selectedProperty());
        ratingBox.managedProperty().bind(byRating.selectedProperty());

        limit.setEditable(true);
        limit.setPrefWidth(80);
        rank.setDefaultButton(true);
        rank.setMaxWidth(Double.MAX_VALUE);
        rank.setOnAction(e -> onRank.run());
        HBox runRow = new HBox(10, new Label("Show top"), limit);
        runRow.setAlignment(Pos.CENTER_LEFT);
        VBox settings = new VBox(10, Controls.section("What to rank"), byStat, statBox, byRating, ratingBox,
                Controls.section("Which players"), filters, runRow, rank);
        settings.setPadding(new Insets(14));
        settings.getStyleClass().add("settings");
        ScrollPane settingsScroll = new ScrollPane(settings);
        settingsScroll.setFitToWidth(true);
        settingsScroll.setPrefWidth(330);
        settingsScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        settingsScroll.getStyleClass().add("settings-scroll");

        table = Controls.table("No ranking yet", e -> onOpen.accept(e.season()),
                tickColumn(),
                Controls.numberColumn("#", 45, e -> (double) e.rank(), v -> String.valueOf(v.intValue())),
                Controls.column("Player", 190, false, e -> e.season().getPlayer().getName()),
                Controls.column("Season", 70, false, e -> e.season().getSeason().label()),
                Controls.column("Competition", 120, false, e -> e.season().getCompetition().label()),
                Controls.column("Club", 160, false, e -> e.season().getClub()),
                Controls.column("Role", 100, false, e -> e.season().getRole().label()),
                Controls.numberColumn("Min", 60, e -> (double) e.season().getMinutes(), v -> String.valueOf(v.intValue())),
                Controls.column("Age", 45, true, e -> Formats.age(e.season().getAge())),
                Controls.numberColumn("Value", 80, RankingEntry::value, v -> Formats.value(OptionalDouble.of(v))));
        source = Controls.column("Source", 170, false,
                e -> rankedStat == null ? "" : e.season().origin(rankedStat).label());
        source.setVisible(false);
        table.getColumns().add(source);
        VBox.setVgrow(table, Priority.ALWAYS);
        for (Button b : new Button[]{open, compare, shortlist}) {
            b.setDisable(true);
        }
        export.setDisable(true);
        table.getSelectionModel().selectedItemProperty().addListener((o, a, e) -> {
            open.setDisable(e == null);
            shortlist.setDisable(e == null);
        });
        open.setOnAction(e -> onOpen.accept(selected()));
        compare.getStyleClass().add("primary");
        compare.setOnAction(e -> {
            List<PlayerSeason> list = table.getItems().stream().map(RankingEntry::season).filter(ticked::contains).toList();
            onCompareTicked.accept(new ArrayList<>(list));
        });
        shortlist.setOnAction(e -> onAddToShortlist.accept(selected()));
        export.setOnAction(e -> onExport.run());
        HBox actions = new HBox(10, compare, open, shortlist, export, message);
        actions.setAlignment(Pos.CENTER_LEFT);

        changes = Controls.table("Click \"Show rank changes\"", c -> onOpen.accept(c.season()),
                Controls.column("Player", 190, false, c -> c.season().getPlayer().getName()),
                Controls.column("Season", 70, false, c -> c.season().getSeason().label()),
                Controls.column("Competition", 120, false, c -> c.season().getCompetition().label()),
                Controls.numberColumn("Rank now", 80, c -> (double) c.rankFrom(), v -> String.valueOf(v.intValue())),
                Controls.numberColumn("Rank with preset", 120, c -> (double) c.rankTo(), v -> String.valueOf(v.intValue())),
                Controls.numberColumn("Change", 80, c -> (double) c.change(), v -> String.format(Locale.ROOT, "%+d", v.intValue())));
        changes.setPrefHeight(260);
        showChanges.setOnAction(e -> onShowChanges.accept(changesWith.getValue()));
        exportChanges.setDisable(true);
        exportChanges.setOnAction(e -> onExportChanges.run());
        HBox changesRow = new HBox(10, new Label("Compare the current weights with"), changesWith, showChanges,
                exportChanges);
        changesRow.setAlignment(Pos.CENTER_LEFT);
        changesRow.disableProperty().bind(byRating.selectedProperty().not());
        TitledPane changesPane = new TitledPane("Who moved? Rank changes between two weightings",
                new VBox(8, changesRow, changesInfo, changes));
        changesPane.setExpanded(false);
        changesPane.visibleProperty().bind(byRating.selectedProperty());
        changesPane.managedProperty().bind(byRating.selectedProperty());

        Label tickHelp = Controls.muted("Tick up to 4 players and click \"Compare ticked\"; double-click a row to open the player.");
        VBox results = new VBox(10, resultTitle, resultInfo, tickHelp, table, actions, changesPane);
        results.setPadding(new Insets(14));
        root.setLeft(settingsScroll);
        root.setCenter(results);
    }

    public void setOnRank(Runnable h) { onRank = h; }
    public void setOnPresetSelected(Consumer<RatingWeights> h) { onPresetSelected = h; }
    public void setOnWeightChanged(BiConsumer<StatCategory, Double> h) { onWeightChanged = h; }
    public void setOnOpen(Consumer<PlayerSeason> h) { onOpen = h; }
    public void setOnCompareTicked(Consumer<List<PlayerSeason>> h) { onCompareTicked = h; }
    public void setOnAddToShortlist(Consumer<PlayerSeason> h) { onAddToShortlist = h; }
    public void setOnExport(Runnable h) { onExport = h; }
    public void setOnShowChanges(Consumer<RatingWeights> h) { onShowChanges = h; }
    public void setOnExportChanges(Runnable h) { onExportChanges = h; }

    public Mode mode() {
        return byStat.isSelected() ? Mode.STATISTIC : Mode.RATING;
    }

    public StatDefinition stat() {
        return stat.getValue();
    }

    public ScaleStrategy scale() {
        return scale.getValue();
    }

    public int limit() {
        Integer v = limit.getValue();
        return v == null ? 50 : v;
    }

    public PlayerFilterChoice filterChoice() {
        return filters.choice();
    }

    PlayerFilterPanel filters() {
        return filters;
    }

    /** Moves the sliders to these weights and shows each group's share. */
    public void showWeights(RatingWeights w, boolean fromPreset) {
        updating = true;
        try {
            if (fromPreset) {
                preset.setValue(w);
            }
            for (StatCategory c : RatingWeights.GROUPS) {
                sliders.get(c).setValue(w.raw(c));
                shares.get(c).setText(String.format(Locale.ROOT, "%.2f · %.0f%%", w.raw(c), 100 * w.share(c)));
            }
            weightsName.setText("Current weights: " + w.name());
        } finally {
            updating = false;
        }
    }

    public void showRanking(Ranking r) {
        rankedStat = r.stat();
        source.setVisible(rankedStat != null && r.entries().stream()
                .anyMatch(e -> !e.season().origin(rankedStat).label().isEmpty()));
        resultTitle.setText(r.title());
        resultInfo.setText(r.entries().size() + " shown of " + r.candidates() + " player-seasons that pass the filter ("
                + r.filterText() + ")");
        ticked.clear();
        updateCompareButton();
        table.getItems().setAll(r.entries());
        export.setDisable(r.entries().isEmpty());
        message.setText(r.entries().isEmpty() ? "No player passes these filters" : "");
    }

    public void showChanges(String from, String to, List<RankChange> list) {
        changesInfo.setText(list.size() + " player-seasons ranked by both: \"" + from + "\" → \"" + to
                + "\". Biggest movers first; + = moves up.");
        changes.getItems().setAll(list);
        exportChanges.setDisable(list.isEmpty());
    }

    public void showMessage(String text) {
        message.setText(text);
    }

    public void showBusy(String text) {
        resultInfo.setText(text);
    }

    /** Clears the ticks (after the ticked players went to the comparison). */
    public void clearTicks() {
        ticked.clear();
        updateCompareButton();
        table.refresh();
    }

    private void updateCompareButton() {
        compare.setText(ticked.isEmpty() ? "Compare ticked" : "Compare ticked (" + ticked.size() + ")");
        compare.setDisable(ticked.isEmpty());
    }

    private TableColumn<RankingEntry, String> tickColumn() {
        TableColumn<RankingEntry, String> c = new TableColumn<>("");
        c.setPrefWidth(36);
        c.setSortable(false);
        c.setCellFactory(col -> new TableCell<>() {
            private final CheckBox box = new CheckBox();
            {
                box.setOnAction(e -> {
                    RankingEntry entry = getTableRow() == null ? null : getTableRow().getItem();
                    if (entry == null) {
                        return;
                    }
                    if (box.isSelected()) {
                        if (ticked.size() >= ComparisonSession.MAX_PLAYERS) {
                            box.setSelected(false);
                            message.setText("Tick at most " + ComparisonSession.MAX_PLAYERS + " players");
                            return;
                        }
                        ticked.add(entry.season());
                    } else {
                        ticked.remove(entry.season());
                    }
                    message.setText("");
                    updateCompareButton();
                });
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                RankingEntry entry = empty || getTableRow() == null ? null : getTableRow().getItem();
                if (entry == null) {
                    setGraphic(null);
                } else {
                    box.setSelected(ticked.contains(entry.season()));
                    setGraphic(box);
                }
            }
        });
        c.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(""));
        return c;
    }

    /** For scripted checks: tick the rows at these positions. */
    void tick(int... rows) {
        for (int r : rows) {
            ticked.add(table.getItems().get(r).season());
        }
        updateCompareButton();
        table.refresh();
    }

    /** For scripted checks. */
    void chooseScale(String name) {
        scale.getItems().stream().filter(x -> x.name().equals(name)).findFirst().ifPresent(scale::setValue);
    }

    private PlayerSeason selected() {
        RankingEntry e = table.getSelectionModel().getSelectedItem();
        return e == null ? null : e.season();
    }

    /** For scripted checks. */
    void chooseMode(Mode m, String statKey) {
        (m == Mode.STATISTIC ? byStat : byRating).setSelected(true);
        if (statKey != null) {
            stat.getItems().stream().filter(d -> d.getKey().equals(statKey)).findFirst().ifPresent(stat::setValue);
        }
    }

    void choosePreset(String name) {
        preset.getItems().stream().filter(w -> w.name().equals(name)).findFirst().ifPresent(preset::setValue);
    }

    void moveSlider(StatCategory c, double v) {
        sliders.get(c).setValue(v);
    }

    TableView<RankChange> changesTable() {
        return changes;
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
