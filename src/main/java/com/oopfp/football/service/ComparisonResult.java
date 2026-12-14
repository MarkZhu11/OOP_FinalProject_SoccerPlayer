package com.oopfp.football.service;

import com.oopfp.football.model.PlayerSeason;

import java.util.List;

/** UC4 result: one column per player-season, one row per statistic, in one scale. */
public record ComparisonResult(List<PlayerSeason> players, String scaleName, List<ComparisonRow> rows) {

    public ComparisonResult {
        players = List.copyOf(players);
        rows = List.copyOf(rows);
    }
}
