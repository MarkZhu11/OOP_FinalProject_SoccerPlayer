package com.oopfp.football.ui;

import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.filter.Filter;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatCategory;
import com.oopfp.football.service.export.Tables;
import com.oopfp.football.service.ranking.RankChange;
import com.oopfp.football.service.ranking.Ranking;
import com.oopfp.football.service.ranking.RatingWeights;

import java.util.List;
import java.util.Objects;

/** UC1 and UC2: reads the choices from the view, builds the filter and the weights, and loads the ranking. */
public class RankingsController extends AsyncController {

    private final FootballAnalytics analytics;
    private final RankingsView view;
    private final ExportController exporter;
    private final CompareController compare;
    private final Runnable showComparison;
    private RatingWeights weights;
    private Ranking shown;
    private String changesFrom;
    private String changesTo;
    private List<RankChange> shownChanges = List.of();

    public RankingsController(FootballAnalytics analytics, RankingsView view, ExportController exporter,
                              CompareController compare, Runnable showComparison, TaskRunner runner) {
        super(runner);
        this.analytics = Objects.requireNonNull(analytics);
        this.view = Objects.requireNonNull(view);
        this.exporter = Objects.requireNonNull(exporter);
        this.compare = Objects.requireNonNull(compare);
        this.showComparison = Objects.requireNonNull(showComparison);
        this.weights = analytics.ratingPresets().get(0);
        view.showWeights(weights, true);
    }

    public void onPresetSelected(RatingWeights preset) {
        weights = Objects.requireNonNull(preset);
        view.showWeights(weights, true);
    }

    /** The new setting is the current one with one weight changed; the builder checks the range. */
    public void onWeightChanged(StatCategory group, double value) {
        try {
            weights = weights.toBuilder().name("Custom").weight(group, value).build();
            view.showWeights(weights, false);
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
        }
    }

    public RatingWeights weights() {
        return weights;
    }

    public void onRank() {
        Filter<PlayerSeason> filter;
        try {
            filter = view.filterChoice().toFilter();
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
            return;
        }
        int n = view.limit();
        view.showBusy("Ranking…");
        if (view.mode() == RankingsView.Mode.STATISTIC) {
            var stat = view.stat();
            var scale = view.scale();
            runLatest(() -> analytics.rank(stat, scale, filter, n), this::show, this::failed);
        } else {
            RatingWeights w = weights;
            runLatest(() -> analytics.rankByRating(w, filter, n), this::show, this::failed);
        }
    }

    public void onShowChanges(RatingWeights other) {
        Filter<PlayerSeason> filter;
        try {
            filter = view.filterChoice().toFilter();
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage());
            return;
        }
        RatingWeights from = weights;
        runLatest(() -> analytics.rankChanges(from, other, filter), list -> {
            changesFrom = from.name();
            changesTo = other.name();
            shownChanges = list;
            view.showChanges(changesFrom, changesTo, list);
        }, this::failed);
    }

    /** "Compare ticked": the comparison becomes the ticked rows and the Compare page opens. */
    public void onCompareSelected(List<PlayerSeason> seasons) {
        if (seasons.isEmpty()) {
            return;
        }
        compare.compareOnly(seasons, view::showMessage);
        view.clearTicks();
        showComparison.run();
    }

    public void onExport() {
        if (shown != null) {
            exporter.export(Tables.of(shown), view::showMessage);
        }
    }

    public void onExportChanges() {
        if (!shownChanges.isEmpty()) {
            exporter.export(Tables.ofRankChanges(changesFrom, changesTo, shownChanges), view::showMessage);
        }
    }

    Ranking shown() {
        return shown;
    }

    private void show(Ranking r) {
        shown = r;
        view.showRanking(r);
    }

    private void failed(Throwable e) {
        view.showBusy("");
        view.showMessage("Could not rank: " + describe(e));
    }
}
