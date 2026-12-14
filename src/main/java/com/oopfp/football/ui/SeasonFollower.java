package com.oopfp.football.ui;

import com.oopfp.football.model.PlayerSeason;

/**
 * Base of the sections that show the season open on the Player page (Form, Career, Similar, Finishing).
 * A follower is told every new season but loads data only while its tab is visible, and catches up when the
 * tab is opened. Subclasses implement {@link #load} only.
 */
public abstract class SeasonFollower extends AsyncController {

    private PlayerSeason target;
    private PlayerSeason loadedFor;
    private boolean visible;

    protected SeasonFollower(TaskRunner runner) {
        super(runner);
    }

    /** Called by the profile when the user opens another player or season. */
    public final void onSeasonChanged(PlayerSeason ps) {
        target = ps;
        if (visible) {
            refresh();
        }
    }

    /** Called by the navigator when this screen's tab is selected (true) or left (false). */
    public final void onVisibilityChanged(boolean nowVisible) {
        visible = nowVisible;
        if (visible && target != null && target != loadedFor) {
            refresh();
        }
    }

    /** Loads the current season again (after the user changes an option on the screen). */
    public final void refresh() {
        if (target == null) {
            return;
        }
        loadedFor = target;
        load(target);
    }

    public final PlayerSeason current() {
        return target;
    }

    /** The screen-specific step: fetch the data for this season and give it to the view. */
    protected abstract void load(PlayerSeason ps);
}
