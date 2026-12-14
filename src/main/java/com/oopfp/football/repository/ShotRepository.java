package com.oopfp.football.repository;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.shot.Match;
import com.oopfp.football.model.shot.Shot;

import java.util.List;
import java.util.Optional;

/** Read access to the event-data shots and matches (2015-16 and 2017-18 only). */
public interface ShotRepository {

    /** The shots of one player in one competition-season, in match order; empty list when there are none. */
    List<Shot> findByPlayerSeason(int playerId, Competition competition, Season season);

    /** Every shot of one match (both teams), in time order. */
    List<Shot> findByMatch(long matchId);

    Optional<Match> findMatch(long matchId);

    /** Every match, by date. */
    List<Match> findAllMatches();
}
