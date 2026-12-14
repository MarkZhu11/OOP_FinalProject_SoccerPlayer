package com.oopfp.football.ui;

import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.service.RadarData;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Parent;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.util.List;
import java.util.Objects;

/**
 * UC4: radar chart of the compared players' percentiles. Redraws on every change of the comparison; always
 * shows percentiles, whatever the table's scale.
 */
public class RadarChartView extends AbstractChartView implements View, ComparisonListener {

    public static final String TITLE = "Radar";
    private static final double WIDTH = 760;
    private static final double HEIGHT = 560;

    private final FootballAnalytics analytics;
    private final Label emptyState = new Label();
    private final FlowPane legend = new FlowPane(14, 6);
    private final VBox excluded = new VBox(2);
    private final VBox root = new VBox(10);
    private final ComboBox<RadarScale> axis = new ComboBox<>();
    private final Label axisNote = new Label();
    private RadarScale scale = RadarScale.topZoom();
    private RadarData last;

    public RadarChartView(FootballAnalytics analytics) {
        super(WIDTH, HEIGHT);
        this.analytics = Objects.requireNonNull(analytics);
        emptyState.getStyleClass().add("empty-state");
        Label note = new Label("Percentile among qualified players of the same season, role and metric source (100 = best)");
        note.getStyleClass().add("muted");
        root.setPadding(new Insets(14));
        axis.getItems().setAll(RadarScale.topZoom(), RadarScale.linear());
        axis.setValue(axis.getItems().get(0));
        axis.valueProperty().addListener((o, old, s) -> {
            if (s != null) {
                setScale(s);
            }
        });
        axisNote.getStyleClass().add("muted");
        axisNote.setText(scale.description());
        HBox top = new HBox(10, new Label("Radius"), axis, axisNote);
        top.setAlignment(Pos.CENTER_LEFT);
        root.getChildren().addAll(note, top, emptyState, canvas, legend, excluded);
        showEmptyState("Radar needs 2 qualified seasons with event data");
    }

    @Override
    public void onComparisonChanged(ComparisonSession session) {
        RadarData data = analytics.radar(session.getPlayers());
        last = data;
        showExcluded(data);
        if (!data.isDrawable()) {
            showEmptyState("Radar needs 2 qualified seasons with event data");
            return;
        }
        emptyState.setVisible(false);
        emptyState.setManaged(false);
        canvas.setVisible(true);
        canvas.setManaged(true);
        draw(data);
        legend.getChildren().clear();
        int i = 0;
        for (String label : data.series().keySet()) {
            Rectangle swatch = new Rectangle(14, 14, theme.series(i++));
            legend.getChildren().add(new HBox(6, swatch, new Label(label)));
        }
    }

    @Override
    public void setTheme(Theme theme) {
        super.setTheme(theme);
        int i = 0;
        for (var item : legend.getChildren()) {
            ((Rectangle) ((HBox) item).getChildren().get(0)).setFill(theme.series(i++));
        }
    }

    /** Draws the same percentiles on another radial scale. */
    public void setScale(RadarScale s) {
        scale = Objects.requireNonNull(s);
        axisNote.setText(s.description());
        if (last != null && last.isDrawable()) {
            draw(last);
        }
    }

    public void showEmptyState(String text) {
        emptyState.setText(text);
        emptyState.setVisible(true);
        emptyState.setManaged(true);
        canvas.setVisible(false);
        canvas.setManaged(false);
        legend.getChildren().clear();
    }

    private void showExcluded(RadarData data) {
        excluded.getChildren().clear();
        data.gaps().forEach((label, axes) -> addNote(label + ": no value for " + String.join(", ", axes)
                + ", so that corner is skipped"));
        data.excluded().forEach((label, why) -> addNote("Left out: " + label + " (" + why + ")"));
    }

    private void addNote(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("muted");
        excluded.getChildren().add(l);
    }

    private double cx() { return WIDTH / 2; }
    private double cy() { return HEIGHT / 2; }
    private double radius() { return HEIGHT / 2 - 60; }

    private double angle(int i, int n) {
        return -Math.PI / 2 + 2 * Math.PI * i / n;
    }

    @Override
    protected void drawFrame(RadarData data) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        List<String> axes = data.axes();
        int n = axes.size();
        g.setStroke(theme.grid());
        g.setLineWidth(1);
        for (double ring : scale.rings()) {
            double r = radius() * scale.fraction(ring);
            g.setLineWidth(ring == 90 ? 1.8 : 1);
            double[] xs = new double[n];
            double[] ys = new double[n];
            for (int i = 0; i < n; i++) {
                xs[i] = cx() + r * Math.cos(angle(i, n));
                ys[i] = cy() + r * Math.sin(angle(i, n));
            }
            g.strokePolygon(xs, ys, n);
        }
        g.setFill(theme.text());
        g.setFont(Font.font("Space Grotesk", FontWeight.BOLD, 12));
        g.setTextBaseline(VPos.CENTER);
        for (int i = 0; i < n; i++) {
            double a = angle(i, n);
            g.strokeLine(cx(), cy(), cx() + radius() * Math.cos(a), cy() + radius() * Math.sin(a));
            double lx = cx() + (radius() + 18) * Math.cos(a);
            double ly = cy() + (radius() + 18) * Math.sin(a);
            double c = Math.cos(a);
            g.setTextAlign(Math.abs(c) < 0.2 ? TextAlignment.CENTER : c > 0 ? TextAlignment.LEFT : TextAlignment.RIGHT);
            g.fillText(axes.get(i), lx, ly);
        }
        g.setFill(theme.mutedText());
        g.setFont(Font.font("Space Mono", 10));
        g.setTextAlign(TextAlignment.LEFT);
        g.setLineWidth(1);
        for (double ring : scale.rings()) {
            g.fillText(String.valueOf((int) ring), cx() + 3, cy() - radius() * scale.fraction(ring) - 6);
        }
    }

    @Override
    protected void drawSeries(RadarData data) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        int n = data.axes().size();
        int s = 0;
        for (double[] values : data.series().values()) {
            Color color = theme.series(s++);
            // an axis without a value is skipped: the shape joins its two neighbours
            double[] xs = new double[n];
            double[] ys = new double[n];
            int k = 0;
            for (int i = 0; i < n; i++) {
                if (Double.isNaN(values[i])) {
                    continue;
                }
                double r = radius() * scale.fraction(values[i]);
                xs[k] = cx() + r * Math.cos(angle(i, n));
                ys[k] = cy() + r * Math.sin(angle(i, n));
                k++;
            }
            g.setFill(color.deriveColor(0, 1, 1, 0.18));
            g.fillPolygon(xs, ys, k);
            g.setStroke(color);
            g.setLineWidth(2);
            g.strokePolygon(xs, ys, k);
            g.setFill(color);
            for (int i = 0; i < k; i++) {
                g.fillOval(xs[i] - 3, ys[i] - 3, 6, 6);
            }
        }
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
