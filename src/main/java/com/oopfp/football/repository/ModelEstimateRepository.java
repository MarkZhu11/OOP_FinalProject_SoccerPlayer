package com.oopfp.football.repository;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.ModelEstimate;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Season;

import java.util.Optional;

/** The pipeline's player-model results (finishing skill; npxG / xA estimates for seasons without event data). */
public interface ModelEstimateRepository {

    Optional<ModelEstimate> find(int playerId, Competition competition, Season season);

    default Optional<ModelEstimate> find(PlayerSeason ps) {
        return find(ps.getPlayer().getId(), ps.getCompetition(), ps.getSeason());
    }
}
