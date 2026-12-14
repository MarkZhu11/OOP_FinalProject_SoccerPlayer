package com.oopfp.football.ui;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.service.ranking.MetricPoint;
import com.oopfp.football.service.scale.ScaleStrategy;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.ScatterChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

/** UC3: a scatter chart of two statistics for the filtered player-seasons. */
public class ScatterView implements View {
    private final VBox root = new VBox(10);
    private final PlayerFilterPanel filters = new PlayerFilterPanel();
    private final ComboBox<StatDefinition> x;
    private final ComboBox<StatDefinition> y;
    private final ComboBox<ScaleStrategy> scale;
    private final NumberAxis horizontal = new NumberAxis();
    private final NumberAxis vertical = new NumberAxis();
    private final ScatterChart<Number, Number> chart = new ScatterChart<>(horizontal, vertical);
    private final Label message = Controls.message();
    private Runnable draw = () -> { };

    public ScatterView(List<StatDefinition> stats, List<ScaleStrategy> scales) {
        x = Controls.combo(stats, StatDefinition::getLabel);
        y = Controls.combo(stats, StatDefinition::getLabel);
        stats.stream().filter(stat -> stat.getKey().equals("assists")).findFirst().ifPresent(y::setValue);
        scale = Controls.combo(scales, ScaleStrategy::name);
        filters.set(Season.of(PlayerFilterPanel.LAST_SEASON), null, null, 900);
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        Button plot = new Button("Plot");
        plot.setOnAction(e -> draw.run());
        root.setPadding(new Insets(14));
        root.getChildren().addAll(new HBox(8, new Label("X"), x, new Label("Y"), y, scale, plot),
                filters, message, chart);
        VBox.setVgrow(chart, Priority.ALWAYS);
    }

    public StatDefinition horizontalStat() { return x.getValue(); }
    public StatDefinition verticalStat() { return y.getValue(); }
    public ScaleStrategy scale() { return scale.getValue(); }
    public PlayerFilterChoice filterChoice() { return filters.choice(); }
    public void setOnPlot(Runnable draw) { this.draw = draw; }
    public void showMessage(String text) { message.setText(text); }

    public void render(List<MetricPoint> points, StatDefinition xStat, StatDefinition yStat,
                       ScaleStrategy selectedScale, Consumer<PlayerSeason> open) {
        horizontal.setLabel(xStat.getLabel() + " (" + selectedScale.name() + ")");
        vertical.setLabel(yStat.getLabel() + " (" + selectedScale.name() + ")");
        XYChart.Series<Number, Number> series = new XYChart.Series<>();
        for (var point : points) {
            XYChart.Data<Number, Number> data = new XYChart.Data<>(point.x(), point.y());
            data.nodeProperty().addListener((observable, old, node) -> {
                if (node != null) {
                    Tooltip.install(node, new Tooltip(point.season() + "\n" + point.season().origin(xStat).label()
                            + " / " + point.season().origin(yStat).label()));
                    node.setOnMouseClicked(event -> open.accept(point.season()));
                }
            });
            series.getData().add(data);
        }
        chart.getData().setAll(List.of(series));
        message.setText(points.isEmpty() ? "No player-seasons have both values." : points.size() + " player-seasons");
    }

    @Override public String title() { return "Scatter"; }
    @Override public Parent root() { return root; }
}
