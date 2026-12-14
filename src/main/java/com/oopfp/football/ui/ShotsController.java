package com.oopfp.football.ui;

import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.filter.Filter;
import com.oopfp.football.filter.ShotFilterBuilder;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.shot.BodyPart;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.model.shot.ShotOutcome;
import com.oopfp.football.model.shot.Situation;
import com.oopfp.football.service.export.Tables;
import com.oopfp.football.service.shot.FinishingReport;
import com.oopfp.football.service.shot.ShotMap;
import com.oopfp.football.service.xg.XgModel;

import java.util.List;
import java.util.Objects;

/**
 * UC10: follows the profile's season and loads the shot map and the finishing report with the chosen xG model
 * and filters.
 */
public class ShotsController extends SeasonFollower {

    private final FootballAnalytics analytics;
    private final ShotsView view;
    private final MatchController matches;
    private final ExportController exporter;
    private ShotOptions options;
    private ShotMap shown;

    public ShotsController(FootballAnalytics analytics, ShotsView view, MatchController matches,
                           ExportController exporter, TaskRunner runner) {
        super(runner);
        this.analytics = Objects.requireNonNull(analytics);
        this.view = Objects.requireNonNull(view);
        this.matches = Objects.requireNonNull(matches);
        this.exporter = Objects.requireNonNull(exporter);
        this.options = view.options();
    }

    public void onOptionsChanged(ShotOptions o) {
        options = Objects.requireNonNull(o);
        refresh();
    }

    /** UC10: open the match of a shot in the Match tab, valued with the same xG model. */
    public void onOpenMatch(Shot shot) {
        matches.show(shot.getMatchId(), options.model());
    }

    /** S4 */
    public void onExport() {
        if (shown != null) {
            exporter.export(Tables.of(shown), view::showMessage);
        }
    }

    @Override
    protected void load(PlayerSeason ps) {
        shown = null;
        ShotOptions o = options;
        String label = ps.label() + " · " + ps.getCompetition().label();
        view.showLoading(label);
        runLatest(() -> {
                    List<Shot> shots = analytics.recordedShots(ps);
                    if (shots.isEmpty()) {
                        return null;
                    }
                    List<XgModel> models = analytics.xgModels().stream()
                            .filter(model -> shots.stream().anyMatch(model::supports)).toList();
                    if (models.isEmpty()) {
                        models = List.of(analytics.xgModels().get(0));
                    }
                    XgModel selected = models.contains(o.model()) ? o.model() : models.get(0);
                    ShotOptions active = new ShotOptions(selected, o.body(), o.phase(), o.result(),
                            o.excludePenalties(), o.minXg());
                    return new Loaded(analytics.shotMap(ps, selected, filterFor(active)),
                            analytics.finishing(ps, selected), active, models);
                },
                r -> {
                    if (r == null) {
                        view.showNoShots(label, "No shot data for this player-season.");
                        return;
                    }
                    options = r.options();
                    view.setModels(r.models(), options.model());
                    shown = r.map();
                    view.render(r.map(), r.report());
                },
                e -> view.showMessage("Could not load the shots: " + describe(e)));
    }

    private record Loaded(ShotMap map, FinishingReport report, ShotOptions options, List<XgModel> models) {
    }

    /** UC10: the user's choices as one composite filter, built with the ShotFilterBuilder. */
    static Filter<Shot> filterFor(ShotOptions o) {
        ShotFilterBuilder b = new ShotFilterBuilder();
        switch (o.body()) {
            case FOOT -> b.bodyParts(BodyPart.RIGHT_FOOT, BodyPart.LEFT_FOOT);
            case HEAD -> b.bodyParts(BodyPart.HEAD);
            case ALL -> { }
        }
        switch (o.phase()) {
            case OPEN_PLAY -> b.situations(Situation.OPEN_PLAY, Situation.ASSISTED, Situation.FAST_BREAK);
            case SET_PIECES -> b.situations(Situation.SET_PIECE, Situation.CORNER, Situation.FREE_KICK);
            case PENALTIES -> b.situations(Situation.PENALTY);
            case ALL -> { }
        }
        switch (o.result()) {
            case GOALS -> b.outcomes(ShotOutcome.GOAL);
            case ON_TARGET -> b.outcomes(ShotOutcome.GOAL, ShotOutcome.SAVED);
            case NOT_SCORED -> b.outcomes(ShotOutcome.SAVED, ShotOutcome.BLOCKED, ShotOutcome.OFF_TARGET);
            case ALL -> { }
        }
        if (o.excludePenalties()) {
            b.nonPenaltyOnly();
        }
        if (o.minXg() > 0) {
            b.xgBetween(o.model(), o.minXg(), 1.0);
        }
        return b.build();
    }
}
