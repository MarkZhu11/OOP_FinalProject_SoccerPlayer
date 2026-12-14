package com.oopfp.football.service.ranking;

import com.oopfp.football.model.PlayerSeason;

/** One line of a leaderboard. Equal values share a rank (1, 2, 2, 4). */
public record RankingEntry(int rank, PlayerSeason season, double value) {
}
