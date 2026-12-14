package com.oopfp.football.service.shot;

import java.util.List;

/**
 * Totals of a set of shots. {@code xg} sums only the shots the model could value; {@code unvalued} counts the
 * others (so the GUI can say "xG not available for 12 shots").
 */
public record ShotSummary(int shots, int goals, int onTarget, double xg, int unvalued) {

    public static ShotSummary of(List<ShotPoint> points) {
        int goals = 0, onTarget = 0, unvalued = 0;
        double xg = 0;
        for (ShotPoint p : points) {
            if (p.shot().isGoal()) {
                goals++;
            }
            if (p.shot().getOutcome().isOnTarget()) {
                onTarget++;
            }
            if (p.xg().isPresent()) {
                xg += p.xg().getAsDouble();
            } else {
                unvalued++;
            }
        }
        return new ShotSummary(points.size(), goals, onTarget, xg, unvalued);
    }

    /** goals - xG */
    public double goalsMinusXg() {
        return goals - xg;
    }

    /** Average xG per valued shot; NaN without valued shots. */
    public double xgPerShot() {
        int valued = shots - unvalued;
        return valued == 0 ? Double.NaN : xg / valued;
    }

    /** Goals per shot, 0-100; NaN without shots. */
    public double conversionPct() {
        return shots == 0 ? Double.NaN : 100.0 * goals / shots;
    }
}
