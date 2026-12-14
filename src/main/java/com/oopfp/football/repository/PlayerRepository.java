package com.oopfp.football.repository;

import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;

import java.util.List;
import java.util.Optional;

/**
 * Read access to the players. Services use only this interface, so the CSV storage could be replaced
 * without touching them.
 */
public interface PlayerRepository {

    /** Every player, as an unmodifiable list. */
    List<Player> findAll();

    Optional<Player> findById(int id);

    /** Every player-season of every player, as an unmodifiable list. */
    List<PlayerSeason> findAllSeasons();
}
