package com.oopfp.football.repository;

import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Holds the players loaded from player_seasons_all.csv in memory. */
public class CsvPlayerRepository implements PlayerRepository {

    private final PlayerSeasonCsvLoader loader;
    private final Map<Integer, Player> players = new LinkedHashMap<>();
    private List<PlayerSeason> seasons = List.of();

    public CsvPlayerRepository(PlayerSeasonCsvLoader loader) {
        this.loader = Objects.requireNonNull(loader, "loader");
    }

    /**
     * Loads (or reloads) the file and indexes each season's player by id.
     *
     * @return the number of players
     * @throws DataLoadException when the file is missing or has no header
     */
    public int loadFrom(String resource) {
        List<PlayerSeason> loaded = loader.load(resource);
        players.clear();
        for (PlayerSeason ps : loaded) {
            players.putIfAbsent(ps.getPlayer().getId(), ps.getPlayer());
        }
        seasons = List.copyOf(loaded);
        return players.size();
    }

    /** Rows skipped by the last {@link #loadFrom}. */
    public int badRowCount() {
        return loader.badRowCount();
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
