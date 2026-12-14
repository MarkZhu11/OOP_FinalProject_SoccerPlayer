package com.oopfp.football.service.ranking;

import com.oopfp.football.model.PlayerSeason;

/** A player-season's rank under two ratings. {@link #change()} > 0 means it moved UP (e.g. from 12th to 5th: +7). */
public record RankChange(PlayerSeason season, int rankFrom, int rankTo, double scoreFrom, double scoreTo) {

    public int change() {
        return rankFrom - rankTo;
    }
}
