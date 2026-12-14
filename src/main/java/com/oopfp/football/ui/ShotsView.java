package com.oopfp.football.ui;

import com.oopfp.football.model.shot.BodyPart;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.model.shot.ShotOutcome;
import com.oopfp.football.service.shot.FinishingReport;
import com.oopfp.football.service.shot.ShotMap;
import com.oopfp.football.service.shot.ShotPoint;
import com.oopfp.football.service.shot.ShotSummary;
import com.oopfp.football.service.xg.XgModel;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableView;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.Consumer;

/**
 * UC10: shot map, shot filters, xG model choice and the finishing verdict. Every option change goes to the
 * controller as one {@link ShotOptions}.
 */
public class ShotsView implements View {

    public static final String TITLE = "Shot map";

    private final Label heading = Controls.heading("Shots");
    private final Label subtitle = Controls.muted("Search or pick a player: the shots of the season open on the Player page are drawn here.");
    private final ComboBox<XgModel> model;
    private final ComboBox<ShotOptions.Body> body = Controls.combo(Arrays.asList(ShotOptions.Body.values()),
            ShotOptions.Body::label);
    private final ComboBox<ShotOptions.Phase> phase = Controls.combo(Arrays.asList(ShotOptions.Phase.values()),
            ShotOptions.Phase::label);
    private final ComboBox<ShotOptions.Result> result = Controls.combo(Arrays.asList(ShotOptions.Result.values()),
            ShotOptions.Result::label);
    private final CheckBox noPenalties = new CheckBox("Exclude penalties");
    private final Spinner<Double> minXg = new Spinner<>(0.0, 1.0, 0.0, 0.05);
    private final Label modelNote = Controls.muted("");
    private final PitchCanvas pitch = new PitchCanvas(520);
    private final Map<ShotOutcome, Circle> legendDots = new EnumMap<>(ShotOutcome.class);
    private final HBox legend = buildLegend();
    private final GridPane summary = new GridPane();
    private final Label selectedShot = Controls.muted("Click a dot to see the shot; double-click a row to open its match.");
    private final GridPane finishing = new GridPane();
    private final Label verdict = new Label();
    private final TableView<ShotPoint> table;
    private final Button openMatch = new Button("Open match");
    private final Button export = new Button("Export CSV");
    private final Label message = Controls.message();
    private final Label filterText = Controls.muted("");
    private final VBox content = new VBox(10);
    private final ScrollPane root = new ScrollPane(content);
    private boolean updating;

    private Consumer<ShotOptions> onOptionsChanged = o -> { };
    private Consumer<Shot> onOpenMatch = s -> { };
    private Runnable onExport = () -> { };

    public ShotsView(List<XgModel> models) {
        model = Controls.combo(models, XgModel::name);
        minXg.setEditable(true);
        minXg.setPrefWidth(80);
        model.valueProperty().addListener((o, a, b) -> optionsChanged());
        body.valueProperty().addListener((o, a, b) -> optionsChanged());
        phase.valueProperty().addListener((o, a, b) -> optionsChanged());
        result.valueProperty().addListener((o, a, b) -> optionsChanged());
        noPenalties.selectedProperty().addListener((o, a, b) -> optionsChanged());
        minXg.valueProperty().addListener((o, a, b) -> optionsChanged());

        table = Controls.table("No shots", p -> onOpenMatch.accept(p.shot()),
                Controls.column("Date", 95, false, p -> p.shot().getDate().toString()),
                Controls.column("Opponent", 160, false, p -> p.shot().getOpponent().name()),
                Controls.column("Min", 45, true, p -> String.valueOf(p.shot().getMinute())),
                Controls.column("Body part", 90, false, p -> p.shot().getBodyPart().label()),
                Controls.column("Situation", 110, false, p -> p.shot().getSituation().label()),
                Controls.column("Outcome", 90, false, p -> p.shot().getOutcome().label()),
                Controls.numberColumn("Distance (m)", 90, p -> p.shot().getDistanceM(), Formats::one),
                Controls.numberColumn("xG", 70, p -> p.xg().orElse(Double.NaN), Formats::xg));
        table.setPrefHeight(260);
        table.getSelectionModel().selectedItemProperty().addListener((o, a, p) -> {
            openMatch.setDisable(p == null);
            if (p != null) {
                pitch.select(p);
                describe(p);
            }
        });
        pitch.setOnSelect(p -> {
            table.getSelectionModel().select(p);
            table.scrollTo(p);
        });
        openMatch.setDisable(true);
        openMatch.setOnAction(e -> onOpenMatch.accept(table.getSelectionModel().getSelectedItem().shot()));
        export.setOnAction(e -> onExport.run());

        HBox modelRow = new HBox(10, new Label("xG model"), model, modelNote);
        modelRow.setAlignment(Pos.CENTER_LEFT);
        FlowPane options = new FlowPane(10, 8, new Label("Body part"), body, new Label("Situation"), phase,
                new Label("Outcome"), result, new Label("Min xG"), minXg, noPenalties);
        options.setAlignment(Pos.CENTER_LEFT);

        summary.setHgap(14);
        summary.setVgap(4);
        finishing.setHgap(14);
        finishing.setVgap(4);
        verdict.setWrapText(true);
        verdict.setStyle("-fx-font-weight: bold;");
        TitledPane summaryPane = new TitledPane("Shots shown", new VBox(6, summary, legend));
        summaryPane.setCollapsible(false);
        TitledPane finishingPane = new TitledPane("Finishing (non-penalty shots, this xG model)",
                new VBox(8, verdict, finishing));
        finishingPane.setCollapsible(false);
        VBox side = new VBox(10, summaryPane, finishingPane, selectedShot);
        side.setPrefWidth(400);
        selectedShot.setMaxWidth(400);
        HBox middle = new HBox(14, pitch, side);
        HBox actions = new HBox(10, openMatch, export, message);
        actions.setAlignment(Pos.CENTER_LEFT);

        content.setPadding(new Insets(14));
        content.getChildren().addAll(heading, subtitle, modelRow, options, middle, filterText, table, actions);
        root.setFitToWidth(true);
        modelNote.setText(model.getValue() == null ? "" : model.getValue().description());
    }

    public void setOnOptionsChanged(Consumer<ShotOptions> h) { onOptionsChanged = h; }
    public void setOnOpenMatch(Consumer<Shot> h) { onOpenMatch = h; }
    public void setOnExport(Runnable h) { onExport = h; }

    public ShotOptions options() {
        Double v = minXg.getValue();
        return new ShotOptions(model.getValue(), body.getValue(), phase.getValue(), result.getValue(),
                noPenalties.isSelected(), v == null ? 0 : v);
    }

    public void setModels(List<XgModel> choices, XgModel selected) {
        updating = true;
        try {
            model.getItems().setAll(choices);
            model.setValue(selected);
        } finally {
            updating = false;
        }
    }

    private void optionsChanged() {
        if (model.getValue() != null) {
            modelNote.setText(model.getValue().description());
        }
        if (!updating) {
            onOptionsChanged.accept(options());
        }
    }

    public void showLoading(String who) {
        heading.setText("Shots · " + who);
        subtitle.setText("Loading the shot data (the first time takes a few seconds)…");
    }

    /** A season without shot data (UC10 alternative flow). */
    public void showNoShots(String who, String reason) {
        heading.setText("Shots · " + who);
        subtitle.setText(reason);
        pitch.setPoints(List.of());
        table.getItems().clear();
        summary.getChildren().clear();
        finishing.getChildren().clear();
        verdict.setText("");
        filterText.setText("");
        export.setDisable(true);
    }

    public void render(ShotMap map, FinishingReport report) {
        heading.setText("Shots · " + map.season().label() + " · " + map.season().getCompetition().label());
        subtitle.setText("Dot size = xG, colour = outcome. Goal at the top.");
        pitch.setPoints(map.points());
        table.getItems().setAll(map.points());
        filterText.setText("Filter: " + map.filterText() + "   ·   model: " + map.modelName());
        export.setDisable(map.points().isEmpty());
        message.setText(map.points().isEmpty() ? "No shot matches these filters" : "");
        selectedShot.setText("Click a dot to see the shot; double-click a row to open its match.");

        ShotSummary s = map.summary();
        summary.getChildren().clear();
        int r = 0;
        r = row(summary, r, "Shots", String.valueOf(s.shots()));
        r = row(summary, r, "Goals", String.valueOf(s.goals()));
        r = row(summary, r, "On target", String.valueOf(s.onTarget()));
        r = row(summary, r, "xG", Formats.xg(s.xg()));
        r = row(summary, r, "Goals − xG", Formats.signed(s.goalsMinusXg()));
        r = row(summary, r, "xG per shot", Formats.xg(s.xgPerShot()));
        r = row(summary, r, "Conversion", Formats.pct(s.conversionPct()));
        if (s.unvalued() > 0) {
            row(summary, r, "Not valued", s.unvalued() + " shots (this model has no value for them)");
        }

        finishing.getChildren().clear();
        verdict.setText(report.verdict().text());
        ShotSummary np = report.nonPenalty();
        int f = 0;
        f = row(finishing, f, "Non-penalty goals / xG", np.goals() + " / " + Formats.xg(np.xg()));
        f = row(finishing, f, "P(≥ goals by luck)", Formats.pct(100 * report.pAtLeastGoals()));
        f = row(finishing, f, "P(at most this many)", Formats.pct(100 * report.pAtMostGoals()));
        for (Map.Entry<BodyPart, ShotSummary> e : report.byBodyPart().entrySet()) {
            ShotSummary b = e.getValue();
            f = row(finishing, f, e.getKey().label(), b.goals() + " goals from " + b.shots() + " shots, xG "
                    + Formats.xg(b.xg()));
        }
        String skill = report.finishingSkill().isPresent()
                ? String.format(Locale.ROOT, "%.2f (80%%: %.2f to %.2f)", report.finishingSkill().getAsDouble(),
                report.finishingLo80().orElse(Double.NaN), report.finishingHi80().orElse(Double.NaN))
                : "n/a (qualified event seasons only)";
        row(finishing, f, "Finishing skill (pipeline)", skill);
    }

    public void showMessage(String text) {
        message.setText(text);
    }

    private void describe(ShotPoint p) {
        Shot s = p.shot();
        selectedShot.setText(String.format(Locale.ROOT, "%s vs %s, minute %d: %s, %s, %.1f m from goal → %s, xG %s",
                s.getDate(), s.getOpponent().name(), s.getMinute(), s.getBodyPart().label(), s.getSituation().label(),
                s.getDistanceM(), s.getOutcome().label(), Formats.xg(p.xg().orElse(Double.NaN))));
    }

    private static int row(GridPane g, int r, String label, String value) {
        Label l = new Label(label);
        l.getStyleClass().add("muted");
        Label v = new Label(value);
        v.setWrapText(true);
        g.add(l, 0, r);
        g.add(v, 1, r);
        return r + 1;
    }

    /** Shared setting S5: the pitch and the legend dots follow the theme. */
    public void setTheme(Theme theme) {
        pitch.setTheme(theme);
        legendDots.forEach((outcome, dot) -> dot.setFill(pitch.colour(outcome)));
    }

    private HBox buildLegend() {
        HBox box = new HBox(10);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().addAll(dot(ShotOutcome.GOAL, "Goal"), dot(ShotOutcome.SAVED, "Saved"),
                dot(ShotOutcome.BLOCKED, "Blocked"), dot(ShotOutcome.OFF_TARGET, "Off target"));
        return box;
    }

    private HBox dot(ShotOutcome outcome, String text) {
        Circle circle = new Circle(5, pitch.colour(outcome));
        legendDots.put(outcome, circle);
        HBox h = new HBox(4, circle, new Label(text));
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    /** For scripted checks. */
    void choose(String modelName, ShotOptions.Body b, ShotOptions.Phase p, ShotOptions.Result r, boolean noPens) {
        updating = true;
        try {
            model.getItems().stream().filter(m -> m.name().equals(modelName)).findFirst().ifPresent(model::setValue);
            body.setValue(b);
            phase.setValue(p);
            result.setValue(r);
            noPenalties.setSelected(noPens);
        } finally {
            updating = false;
        }
        onOptionsChanged.accept(options());
    }

    TableView<ShotPoint> table() {
        return table;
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
