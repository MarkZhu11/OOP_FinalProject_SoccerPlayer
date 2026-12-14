package com.oopfp.football.ui;

import com.oopfp.football.service.shot.XgRace;
import com.oopfp.football.service.shot.XgRaceStep;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.Locale;

/** UC10 match story: both teams' xG race and the result the chances deserved. */
public class MatchView implements View {

    public static final String TITLE = "Match";

    private final Label heading = Controls.heading("Match");
    private final Label subtitle = Controls.muted("In Shot map, double-click a shot (or click \"Open match\").");
    private final Label score = new Label();
    private final Label deserved = new Label();
    private final ProgressBar homeBar = new ProgressBar(0);
    private final ProgressBar drawBar = new ProgressBar(0);
    private final ProgressBar awayBar = new ProgressBar(0);
    private final Label homeP = new Label();
    private final Label drawP = new Label();
    private final Label awayP = new Label();
    private final NumberAxis minute = new NumberAxis("Minute", 0, 95, 15);
    private final NumberAxis xg = new NumberAxis();
    private final LineChart<Number, Number> chart = new LineChart<>(minute, xg);
    private final TableView<XgRaceStep> table;
    private final VBox root = new VBox(10);
    private XgRace race;

    public MatchView() {
        xg.setLabel("xG so far");
        chart.setCreateSymbols(false);
        chart.setAnimated(false);
        chart.setPrefHeight(330);
        score.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        deserved.getStyleClass().add("muted");
        homeBar.setStyle("-fx-accent: CHART_COLOR_1;");   // the same colours as the two chart lines (theme CSS)
        drawBar.setStyle("-fx-accent: CHART_COLOR_5;");
        awayBar.setStyle("-fx-accent: CHART_COLOR_2;");
        for (ProgressBar b : new ProgressBar[]{homeBar, drawBar, awayBar}) {
            b.setPrefWidth(150);
        }
        table = Controls.table("No shots", null,
                Controls.column("Min", 45, true, s -> String.valueOf(s.shot().getMinute())),
                Controls.column("Team", 170, false, s -> s.shot().getTeam().name()),
                Controls.column("Player", 170, false, s -> s.shot().getPlayerName()),
                Controls.column("Situation", 110, false, s -> s.shot().getSituation().label()),
                Controls.column("Outcome", 90, false, s -> s.shot().getOutcome().label()),
                Controls.column("xG", 60, true, s -> Formats.xg(s.xg())),
                Controls.column("Home xG", 75, true, s -> Formats.xg(s.homeXg())),
                Controls.column("Away xG", 75, true, s -> Formats.xg(s.awayXg())));
        VBox.setVgrow(table, Priority.ALWAYS);
        HBox probs = new HBox(10, homeP, homeBar, drawP, drawBar, awayP, awayBar);
        probs.setAlignment(Pos.CENTER_LEFT);
        root.setPadding(new Insets(14));
        root.getChildren().addAll(heading, subtitle, score, deserved, probs, chart, table);
    }

    public void render(XgRace r) {
        race = r;
        var m = r.match();
        heading.setText(m.label());
        subtitle.setText(m.date() + " · " + m.competition().label() + " " + m.season().label() + " · data: "
                + m.source().label() + " · xG model: " + r.modelName());
        score.setText(String.format(Locale.ROOT, "Goals %d – %d      xG %.2f – %.2f", r.homeGoals(), r.awayGoals(),
                r.homeXg(), r.awayXg()));
        deserved.setText("Result the chances deserved (every shot played again many times):");
        homeP.setText(m.home().name() + " win " + Formats.pct(100 * r.homeWinProbability()));
        drawP.setText("Draw " + Formats.pct(100 * r.drawProbability()));
        awayP.setText(m.away().name() + " win " + Formats.pct(100 * r.awayWinProbability()));
        homeBar.setProgress(r.homeWinProbability());
        drawBar.setProgress(r.drawProbability());
        awayBar.setProgress(r.awayWinProbability());

        // step lines: flat until a shot, then a jump by its xG
        XYChart.Series<Number, Number> home = new XYChart.Series<>();
        XYChart.Series<Number, Number> away = new XYChart.Series<>();
        home.setName(m.home().name());
        away.setName(m.away().name());
        double h = 0, a = 0;
        int last = 90;
        home.getData().add(new XYChart.Data<>(0, 0));
        away.getData().add(new XYChart.Data<>(0, 0));
        for (XgRaceStep s : r.steps()) {
            int t = s.shot().getMinute();
            last = Math.max(last, t);
            if (s.homeXg() != h) {
                home.getData().add(new XYChart.Data<>(t, h));
                home.getData().add(new XYChart.Data<>(t, s.homeXg()));
                h = s.homeXg();
            }
            if (s.awayXg() != a) {
                away.getData().add(new XYChart.Data<>(t, a));
                away.getData().add(new XYChart.Data<>(t, s.awayXg()));
                a = s.awayXg();
            }
        }
        home.getData().add(new XYChart.Data<>(last, h));
        away.getData().add(new XYChart.Data<>(last, a));
        minute.setUpperBound(Math.max(95, last + 3));
        chart.getData().setAll(home, away);
        chart.setTitle("xG race");
        table.getItems().setAll(r.steps());
    }

    public void showMessage(String text) {
        subtitle.setText(text);
    }

    XgRace shown() {
        return race;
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
