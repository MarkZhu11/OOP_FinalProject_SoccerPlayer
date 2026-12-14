package com.oopfp.football.ui;

import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.service.scale.ScaleStrategy;

import java.util.Objects;
import java.util.function.Consumer;

/** UC7 (SD4): keeps the shown season and scale, gets the profile from the facade and gives it to the view. */
public class ProfileController {

    private final FootballAnalytics analytics;
    private final ProfileView view;
    private PlayerSeason current;
    private ScaleStrategy scale;
    private final Subject<Consumer<PlayerSeason>> seasonListeners = new Subject<>();

    public ProfileController(FootballAnalytics analytics, ProfileView view, ScaleStrategy initialScale) {
        this.analytics = Objects.requireNonNull(analytics);
        this.view = Objects.requireNonNull(view);
        this.scale = Objects.requireNonNull(initialScale);
    }

    /** Opens a player on his latest season. */
    public void showPlayer(Player p) {
        showSeason(p.preferredSeason());
    }

    /** Opens one specific player-season (e.g. a similar-players result). */
    public void showSeason(PlayerSeason ps) {
        current = Objects.requireNonNull(ps);
        refresh();
        seasonListeners.broadcast(l -> l.accept(ps));
    }

    /** The sections that follow the profile (Form, Career, Similar, Finishing) are told about every new season. */
    public void subscribeToSeason(Consumer<PlayerSeason> listener) {
        seasonListeners.subscribe(listener);
    }

    public void onSeasonChanged(PlayerSeason s) {
        showSeason(s);
    }

    public void onScaleSelected(ScaleStrategy s) {
        scale = Objects.requireNonNull(s);
        if (current != null) {
            refresh();
        }
    }

    public PlayerSeason getCurrent() {
        return current;
    }

    private void refresh() {
        view.render(analytics.profile(current, scale), scale, similarDisabledReason(current));
    }

    /** Why "Similar" is disabled for this season, or null when it is enabled (UC9, 1a). */
    private String similarDisabledReason(PlayerSeason ps) {
        if (analytics.canFindSimilar(ps)) {
            return null;
        }
        if (!ps.hasEventData()) {
            return "Similar players need event statistics";
        }
        return "Similar players need a qualified season (attacking role, 900+ league minutes)";
    }
}
