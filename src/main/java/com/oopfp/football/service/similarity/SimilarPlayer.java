package com.oopfp.football.service.similarity;

import com.oopfp.football.model.PlayerSeason;

/** One result of UC9: a candidate season and its similarity score (higher = closer). */
public record SimilarPlayer(PlayerSeason season, double similarity) {
}
