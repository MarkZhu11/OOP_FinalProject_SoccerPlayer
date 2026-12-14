package com.oopfp.football.ui;

import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.filter.Filter;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.service.ranking.MetricPoint;

import java.util.function.Consumer;

/** UC3: plots two statistics with the same filter and scales as the ranking. */
public class ScatterController extends AsyncController {
    private final FootballAnalytics analytics;
    private final ScatterView view;
    private final Consumer<PlayerSeason> open;

    public ScatterController(FootballAnalytics analytics, ScatterView view, TaskRunner runner,
                             Consumer<PlayerSeason> open) {
        super(runner);
        this.analytics = analytics;
        this.view = view;
        this.open = open;
    }

    public void plot() {
        Filter<PlayerSeason> filter;
        try {
            filter = view.filterChoice().toFilter();
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
            return;
        }
        var x = view.horizontalStat();
        var y = view.verticalStat();
        var scale = view.scale();
        view.showMessage("Plotting…");
        runLatest(() -> analytics.metricPairs(x, y, scale, filter),
                points -> view.render(points, x, y, scale, open), e -> view.showMessage(describe(e)));
    }
}
