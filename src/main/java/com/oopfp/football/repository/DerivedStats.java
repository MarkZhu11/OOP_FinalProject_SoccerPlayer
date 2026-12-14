package com.oopfp.football.repository;

import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.model.StatOrigin;

import java.util.Map;
import java.util.Set;

/** Statistics computed from other columns while loading, when the file has no column for them. */
public final class DerivedStats {

    /** (non-penalty goals - npxG) / npxG: +0.25 means 25% more goals than the chances were worth. */
    public static final String FINISHING = "finishing_vs_xg";

    /** Below this npxG a season has too few chances for the ratio to mean anything. */
    public static final double MIN_NP_XG = 3.0;

    public static final Set<String> KEYS = Set.of(FINISHING);

    private DerivedStats() {
    }

    /** Adds the derived values the catalog defines; the value keeps the origin of its npxG. */
    static void addTo(StatCatalog catalog, Map<String, Double> values, Map<String, StatOrigin> origins) {
        if (!catalog.contains(FINISHING) || values.containsKey(FINISHING)) {
            return;
        }
        Double goals = nonPenaltyGoals(values);
        Double xg = values.get("np_xg");
        if (goals == null || xg == null || xg < MIN_NP_XG) {
            return;
        }
        values.put(FINISHING, (goals - xg) / xg);
        StatOrigin origin = origins.get("np_xg");
        if (origin != null) {
            origins.put(FINISHING, origin);
        }
    }

    /** np_goals, or goals minus penalties scored when the event source gave no np_goals. */
    private static Double nonPenaltyGoals(Map<String, Double> values) {
        Double np = values.get("np_goals");
        if (np != null) {
            return np;
        }
        Double goals = values.get("goals");
        Double pens = values.get("pens_scored");
        return goals == null || pens == null ? null : goals - pens;
    }
}
