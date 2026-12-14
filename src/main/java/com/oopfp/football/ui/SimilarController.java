package com.oopfp.football.ui;

import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.service.similarity.SimilarPlayer;
import com.oopfp.football.service.similarity.SimilarityModel;

import java.util.Objects;

/**
 * UC9 (SD6): lists the players most similar to the season open on the Player page, using the chosen
 * similarity model. Follows the profile like the other {@link SeasonFollower}s.
 */
public class SimilarController extends SeasonFollower {

    public static final int RESULTS = 5;

    private final FootballAnalytics analytics;
    private final SimilarPlayersView view;
    private final ProfileController profiles;
    private final CompareController comparison;
    private SimilarityModel model;

    public SimilarController(FootballAnalytics analytics, SimilarPlayersView view, SimilarityModel initialModel,
                             ProfileController profiles, CompareController comparison, TaskRunner runner) {
        super(runner);
        this.analytics = Objects.requireNonNull(analytics);
        this.view = Objects.requireNonNull(view);
        this.model = Objects.requireNonNull(initialModel);
        this.profiles = Objects.requireNonNull(profiles);
        this.comparison = Objects.requireNonNull(comparison);
    }

    public void onModelSelected(SimilarityModel m) {
        model = Objects.requireNonNull(m);
        refresh();
    }

    /** Opens the selected result's profile. */
    public void onResultSelected(SimilarPlayer p) {
        if (p != null) {
            profiles.showSeason(p.season());
        }
    }

    /** Adds the selected result to the comparison. */
    public void onAddSelected(SimilarPlayer p) {
        if (p != null) {
            comparison.addPlayer(p.season(), view::showMessage);
        }
    }

    @Override
    protected void load(PlayerSeason ps) {
        if (!analytics.canFindSimilar(ps)) {
            view.showUnavailable(ps, "This season cannot be compared: similar players need a qualified season "
                    + "(attacking role, 900+ league minutes, no Champions League) with event data. "
                    + "Choose another season in Overview.");
            return;
        }
        SimilarityModel m = model;
        runLatest(() -> analytics.similar(ps, m, RESULTS), list -> view.render(ps, list, m),
                e -> view.showMessage(describe(e)));
    }
}
