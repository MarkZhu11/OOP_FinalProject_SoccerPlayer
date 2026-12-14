package com.oopfp.football.ui;

import com.oopfp.football.model.Player;
import com.oopfp.football.service.career.Career;
import com.oopfp.football.service.career.CareerAlignment;
import com.oopfp.football.service.career.CareerComparison;
import com.oopfp.football.service.career.CareerPoint;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/** UC8: one player's career table and charts. */
public class CareerView implements View {

    public static final String TITLE = "Career";

    private final Label heading = Controls.heading("Career");
    private final Label subtitle = Controls.muted("Search or pick a player: his whole career is shown here.");
    private final TableView<CareerPoint> league = careerTable(true);
    private final TableView<CareerPoint> championsLeague = careerTable(false);
    private final CategoryAxis seasonAxis = new CategoryAxis();
    private final NumberAxis per90Axis = new NumberAxis();
    private final LineChart<String, Number> chart = new LineChart<>(seasonAxis, per90Axis);
    private final VBox content = new VBox(10);
    private final ScrollPane root = new ScrollPane(content);

    public CareerView() {
        per90Axis.setLabel("per 90 minutes");
        chart.setAnimated(false);
        chart.setPrefHeight(280);
        league.setPrefHeight(300);
        championsLeague.setPrefHeight(150);
        TitledPane clPane = new TitledPane("Champions League (kept apart from league seasons)", championsLeague);
        clPane.setExpanded(false);
        content.setPadding(new Insets(14));
        content.getChildren().addAll(heading, subtitle, chart, league, clPane);
        root.setFitToWidth(true);
    }

    public void showLoading(String who) {
        heading.setText("Career · " + who);
    }

    public void render(Career c) {
        heading.setText("Career · " + c.player().getName());
        subtitle.setText(c.league().size() + " league seasons, " + c.championsLeague().size()
                + " Champions League seasons. npxG marked ≈ is the pipeline's estimate (no shot data that season).");
        league.getItems().setAll(c.league());
        championsLeague.getItems().setAll(c.championsLeague());
        XYChart.Series<String, Number> ga = new XYChart.Series<>();
        XYChart.Series<String, Number> xg = new XYChart.Series<>();
        ga.setName("Goals + assists per 90");
        xg.setName("npxG per 90 (measured or estimated)");
        for (CareerPoint p : c.league()) {
            String s = p.season().label();
            if (Double.isFinite(p.goalsAndAssistsPer90())) {
                ga.getData().add(new XYChart.Data<>(s, p.goalsAndAssistsPer90()));
            }
            if (p.npXg().isPresent() && p.minutes() > 0) {
                xg.getData().add(new XYChart.Data<>(s, p.npXg().getAsDouble() * 90 / p.minutes()));
            }
        }
        chart.getData().setAll(ga, xg);
    }

    public void showMessage(String text) {
        subtitle.setText(text);
    }

    private static TableView<CareerPoint> careerTable(boolean withXg) {
        TableView<CareerPoint> t = Controls.table("No seasons", null,
                Controls.column("Season", 70, false, p -> p.season().label()),
                Controls.column("Club", 200, false, p -> String.join(", ", p.clubs())),
                Controls.column("Apps", 50, true, p -> String.valueOf(p.apps())),
                Controls.column("Min", 60, true, p -> String.valueOf(p.minutes())),
                Controls.column("Goals", 55, true, p -> String.valueOf(p.goals())),
                Controls.column("Assists", 60, true, p -> String.valueOf(p.assists())),
                Controls.column("G+A /90", 70, true, p -> Formats.xg(p.goalsAndAssistsPer90())),
                Controls.column("Age", 45, true, p -> Formats.age(p.age())),
                Controls.column("Value", 80, true, p -> Formats.money(p.marketValueEur())));
        if (withXg) {
            t.getColumns().add(Controls.column("npxG", 70, true, p -> p.npXg().isPresent()
                    ? Formats.one(p.npXg().getAsDouble()) + (p.npXgEstimated() ? " ≈" : "") : Formats.NA));
        }
        return t;
    }

    /** For scripted checks. */
    @Override
    public String title() {
        return TITLE;
    }

    @Override
    public Parent root() {
        return root;
    }
}
