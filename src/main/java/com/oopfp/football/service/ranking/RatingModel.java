package com.oopfp.football.service.ranking;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatCategory;

import java.util.Map;
import java.util.OptionalDouble;

/** A single 0-100 rating of a player-season (UC2). */
public interface RatingModel {

    String name();

    /** 0-100, higher is better; empty when this season cannot be rated (basic data, not qualified). */
    OptionalDouble score(PlayerSeason ps);

    /** The 0-100 score of each group that went into the rating (for the "breakdown" bar). Empty map if unrated. */
    Map<StatCategory, Double> groupScores(PlayerSeason ps);
}
