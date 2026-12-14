package com.oopfp.football.service.similarity;

import com.oopfp.football.model.PlayerSeason;

/**
 * How close two player-seasons' profiles are. Higher means closer, similarity(a, a) is the maximum and the
 * score is symmetric. When either profile is incomplete the model returns {@link Double#NaN} and
 * SimilarityService skips that candidate.
 */
public interface SimilarityModel {

    /** Name shown in the GUI, e.g. "Euclidean". */
    String name();

    double similarity(PlayerSeason a, PlayerSeason b);
}
