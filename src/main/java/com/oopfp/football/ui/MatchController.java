package com.oopfp.football.ui;

import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.filter.Filter;
import com.oopfp.football.service.xg.XgModel;

import java.util.Objects;

/** UC10 match story: loads the xG race of one match and shows it. */
public class MatchController extends AsyncController {

    private final FootballAnalytics analytics;
    private final MatchView view;
    private final Runnable showTab;

    /** @param showTab brings the Match tab to the front */
    public MatchController(FootballAnalytics analytics, MatchView view, Runnable showTab, TaskRunner runner) {
        super(runner);
        this.analytics = Objects.requireNonNull(analytics);
        this.view = Objects.requireNonNull(view);
        this.showTab = Objects.requireNonNull(showTab);
    }

    public void show(long matchId, XgModel model) {
        view.showMessage("Loading match…");
        showTab.run();
        runLatest(() -> analytics.matchDetail(matchId, model, Filter.all()), view::render,
                e -> view.showMessage("Could not open the match: " + describe(e)));
    }
}
