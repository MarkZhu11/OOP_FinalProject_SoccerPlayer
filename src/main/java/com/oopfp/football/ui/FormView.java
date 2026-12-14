package com.oopfp.football.ui;

import com.oopfp.football.service.form.FormMetric;
import com.oopfp.football.service.form.FormPoint;
import com.oopfp.football.service.form.FormSeries;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.function.Consumer;

/** UC7 form line: one value per match and its rolling average. */
public class FormView implements View {

    public static final String TITLE = "Form";

    private final Label heading = Controls.heading("Form");
    private final Label subtitle = Controls.muted("Search or pick a player: his match-by-match form is shown here.");
    private final ComboBox<FormMetric> metric = Controls.combo(List.of(), FormMetric::label);
    private final Label total = new Label();
    private final NumberAxis matchAxis = new NumberAxis();
    private final NumberAxis valueAxis = new NumberAxis();
    private final LineChart<Number, Number> chart = new LineChart<>(matchAxis, valueAxis);
    private final TableView<FormPoint> table;
    private final VBox root = new VBox(10);
    private boolean updating;
    private Consumer<FormMetric> onMetricSelected = m -> { };

    public FormView() {
        matchAxis.setLabel("Match of the season");
        matchAxis.setAutoRanging(false);
        matchAxis.setLowerBound(0);
        matchAxis.setTickUnit(5);
        matchAxis.setMinorTickVisible(false);
        chart.setAnimated(false);
        chart.setPrefHeight(330);
        metric.valueProperty().addListener((o, a, m) -> {
            if (!updating && m != null) {
                onMetricSelected.accept(m);
            }
        });
        total.setStyle("-fx-font-weight: bold;");
        table = Controls.table("No matches", null,
                Controls.column("#", 40, true, p -> String.valueOf(rowOf(p))),
                Controls.column("Date", 95, false, p -> p.appearance().date().toString()),
                Controls.column("Competition", 130, false, p -> p.appearance().competition().label()),
                Controls.column("Opponent", 180, false, p -> p.appearance().opponent()),
                Controls.column("Result", 60, false, p -> p.appearance().result()),
                Controls.column("Min", 50, true, p -> String.valueOf(p.appearance().minutes())),
                Controls.column("Value", 70, true, p -> Formats.value(p.value())),
                Controls.column("Rolling avg", 90, true, p -> p.rollingAverage().isPresent()
                        ? Formats.xg(p.rollingAverage().getAsDouble()) : Formats.NA));
        VBox.setVgrow(table, Priority.ALWAYS);
        HBox top = new HBox(10, new Label("Metric"), metric, total);
        top.setAlignment(Pos.CENTER_LEFT);
        root.setPadding(new Insets(14));
        root.getChildren().addAll(heading, subtitle, top, chart, table);
    }

    public void setOnMetricSelected(Consumer<FormMetric> h) { onMetricSelected = h; }

    public void showLoading(String who) {
        heading.setText("Form · " + who);
        subtitle.setText("Loading the match data…");
    }

    public void showMessage(String who, String text) {
        heading.setText("Form · " + who);
        subtitle.setText(text);
        chart.getData().clear();
        table.getItems().clear();
        total.setText("");
    }

    public void render(FormSeries f, List<FormMetric> available) {
        updating = true;
        try {
            metric.getItems().setAll(available);
            metric.setValue(f.metric());
        } finally {
            updating = false;
        }
        heading.setText("Form · " + f.player().getName() + " · " + f.season().label());
        subtitle.setText("Appearances in this dataset. The line averages the last " + f.window()
                + " appearances with a recorded value.");
        total.setText(String.format(Locale.ROOT, "Recorded total: %s across %d appearances", Formats.value(
                OptionalDouble.of(f.total())), f.points().size()));
        XYChart.Series<Number, Number> perMatch = new XYChart.Series<>();
        XYChart.Series<Number, Number> rolling = new XYChart.Series<>();
        perMatch.setName(f.metric().label() + " per match");
        rolling.setName("Rolling average (" + f.window() + ")");
        int i = 1;
        for (FormPoint p : f.points()) {
            final int x = i;
            p.value().ifPresent(v -> perMatch.getData().add(new XYChart.Data<>(x, v)));
            p.rollingAverage().ifPresent(v -> rolling.getData().add(new XYChart.Data<>(x, v)));
            i++;
        }
        matchAxis.setUpperBound(Math.max(5, f.points().size() + 1));
        chart.getData().setAll(perMatch, rolling);
        table.getItems().setAll(f.points());
    }

    private int rowOf(FormPoint p) {
        return table.getItems().indexOf(p) + 1;
    }

    /** For scripted checks. */
    void chooseMetric(FormMetric m) {
        metric.setValue(m);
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
