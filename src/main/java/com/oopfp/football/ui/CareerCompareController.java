package com.oopfp.football.ui;

import com.oopfp.football.facade.FootballAnalytics;

import java.util.Objects;

/** UC5: whenever the compared players change, lines up two of their careers again (in the background). */
public class CareerCompareController extends AsyncController implements ComparisonListener {

    private final FootballAnalytics analytics;
    private final CareerCompareView view;

    public CareerCompareController(FootballAnalytics analytics, CareerCompareView view, TaskRunner runner) {
        super(runner);
        this.analytics = Objects.requireNonNull(analytics);
        this.view = Objects.requireNonNull(view);
        view.setOnChoice(this::onChoice);
    }

    @Override
    public void onComparisonChanged(ComparisonSession session) {
        view.showPlayers(session.getPlayers());
    }

    public void onChoice(CareerCompareView.Choice c) {
        runLatest(() -> analytics.compareCareers(c.a().getPlayer(), c.b().getPlayer(), c.alignment()), view::render,
                e -> view.showMessage("Could not compare: " + describe(e)));
    }
}
