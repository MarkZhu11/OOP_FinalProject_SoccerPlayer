package com.oopfp.football.service.shot;

import com.oopfp.football.model.PlayerSeason;

import java.util.List;

/**
 * What the shot map of UC10 draws: dot size = xG, colour = outcome.
 *
 * @param modelName  the xG model used
 * @param filterText the active shot filter ("all" when none)
 */
public record ShotMap(PlayerSeason season, String modelName, String filterText, List<ShotPoint> points,
                      ShotSummary summary) {

    public ShotMap {
        points = List.copyOf(points);
    }

    public boolean isEmpty() {
        return points.isEmpty();
    }
}
