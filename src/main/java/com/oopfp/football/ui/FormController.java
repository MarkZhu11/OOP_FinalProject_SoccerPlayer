package com.oopfp.football.ui;

import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.service.form.FormMetric;
import com.oopfp.football.service.form.FormSeries;

import java.util.List;
import java.util.Objects;

/** UC7 form line: follows the profile's season and loads the chosen metric match by match. */
public class FormController extends SeasonFollower {

    private final FootballAnalytics analytics;
    private final FormView view;
    private FormMetric metric = FormMetric.GOALS_AND_ASSISTS;

    public FormController(FootballAnalytics analytics, FormView view, TaskRunner runner) {
        super(runner);
        this.analytics = Objects.requireNonNull(analytics);
        this.view = Objects.requireNonNull(view);
    }

    public void onMetricSelected(FormMetric m) {
        metric = Objects.requireNonNull(m);
        refresh();
    }

    @Override
    protected void load(PlayerSeason ps) {
        String who = ps.getPlayer().getName() + " · " + ps.getSeason().label();
        view.showLoading(who);
        FormMetric wanted = metric;
        runLatest(() -> {
            List<FormMetric> available = analytics.formMetrics(ps.getPlayer(), ps.getSeason());
            if (available.isEmpty()) {
                return new Loaded(null, available);
            }
            FormMetric m = available.contains(wanted) ? wanted : available.get(0);
            return new Loaded(analytics.form(ps.getPlayer(), ps.getSeason(), m), available);
        }, r -> {
            if (r.series() == null) {
                view.showMessage(who, "No match data for this season.");
            } else {
                view.render(r.series(), r.available());
            }
        }, e -> view.showMessage(who, "Could not load the matches: " + describe(e)));
    }

    private record Loaded(FormSeries series, List<FormMetric> available) {
    }
}
