package com.oopfp.football.ui;

import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.model.PlayerSeason;

import java.util.Objects;

/** UC8: follows the profile's player and shows his whole career. */
public class CareerController extends SeasonFollower {

    private final FootballAnalytics analytics;
    private final CareerView view;

    public CareerController(FootballAnalytics analytics, CareerView view, TaskRunner runner) {
        super(runner);
        this.analytics = Objects.requireNonNull(analytics);
        this.view = Objects.requireNonNull(view);
    }

    @Override
    protected void load(PlayerSeason ps) {
        view.showLoading(ps.getPlayer().getName());
        runLatest(() -> analytics.career(ps.getPlayer()), view::render,
                e -> view.showMessage("Could not load the career: " + describe(e)));
    }
}
