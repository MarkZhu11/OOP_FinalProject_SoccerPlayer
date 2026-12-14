package com.oopfp.football.service.ranking;

import com.oopfp.football.model.PlayerSeason;

/** One dot of the scatter chart: a player-season and its two values. */
public record MetricPoint(PlayerSeason season, double x, double y) {
}
