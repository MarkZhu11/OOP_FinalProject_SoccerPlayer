package com.oopfp.football.support;

import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.repository.PlayerRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Test double: a repository built from a list of seasons, no file needed. */
public class InMemoryPlayerRepository implements PlayerRepository {

    private final List<PlayerSeason> seasons;
    private final Map<Integer, Player> players = new LinkedHashMap<>();

    public InMemoryPlayerRepository(List<PlayerSeason> seasons) {
        this.seasons = List.copyOf(seasons);
        for (PlayerSeason ps : seasons) {
            players.putIfAbsent(ps.getPlayer().getId(), ps.getPlayer());
        }
    }

    @Override
    public List<Player> findAll() {
        return List.copyOf(players.values());
    }

    @Override
    public Optional<Player> findById(int id) {
        return Optional.ofNullable(players.get(id));
    }

    @Override
    public List<PlayerSeason> findAllSeasons() {
        return seasons;
    }
}
