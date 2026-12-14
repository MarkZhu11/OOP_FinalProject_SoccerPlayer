package com.oopfp.football.repository;

import com.oopfp.football.model.Appearance;
import com.oopfp.football.model.Season;

import java.util.List;

/** Match-by-match appearances, used for the form line (UC7). */
public interface AppearanceRepository {

    /** All appearances of a player, oldest first; empty list for an unknown id. */
    List<Appearance> findByPlayer(int playerId);

    /** The appearances of one season (league and Champions League), oldest first. */
    default List<Appearance> findByPlayerSeason(int playerId, Season season) {
        return findByPlayer(playerId).stream().filter(a -> a.season().equals(season)).toList();
    }
}
