package com.oopfp.football.ui;

import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.model.NameNormalizer;
import com.oopfp.football.model.Player;

import java.util.List;
import java.util.Objects;

/** UC6 (SD4): passes the query to the facade and the result to SearchView. */
public class SearchController {

    private final FootballAnalytics analytics;
    private final SearchView view;

    public SearchController(FootballAnalytics analytics, SearchView view) {
        this.analytics = Objects.requireNonNull(analytics);
        this.view = Objects.requireNonNull(view);
    }

    public void onQueryChanged(String text) {
        if (NameNormalizer.normalize(text).length() < FootballAnalytics.MIN_QUERY_LENGTH) {
            view.clearResults();
            return;
        }
        List<Player> players = analytics.search(text);
        if (players.isEmpty()) {
            view.showMessage("No player found");
        } else {
            view.showResults(players);
        }
    }
}
