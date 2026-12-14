package com.oopfp.football.support;

import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.repository.CsvPlayerRepository;
import com.oopfp.football.repository.PlayerSeasonCsvLoader;
import com.oopfp.football.repository.StatDefinitionCsvLoader;
import com.oopfp.football.service.PercentileTable;

import java.util.List;

/** The small fixture dataset of TDD section 2.1, loaded once per test class instance. */
public class Fixtures {

    public static final String STATS = "/fixtures/stats_small.csv";
    public static final String PLAYERS = "/fixtures/players_small.csv";

    public final StatCatalog catalog;
    public final CsvPlayerRepository repo;
    public final PercentileTable percentiles;

    public Fixtures() {
        catalog = new StatCatalog(new StatDefinitionCsvLoader().load(STATS));
        repo = new CsvPlayerRepository(new PlayerSeasonCsvLoader(catalog));
        repo.loadFrom(PLAYERS);
        percentiles = PercentileTable.build(repo.findAllSeasons(), catalog);
    }

    public StatDefinition stat(String key) {
        return catalog.get(key);
    }

    public Player player(int id) {
        return repo.findById(id).orElseThrow();
    }

    /** The season of player {@code id} starting in {@code startYear}. */
    public PlayerSeason season(int id, int startYear) {
        return player(id).getSeasons().stream()
                .filter(ps -> ps.getSeason().startYear() == startYear).findFirst().orElseThrow();
    }

    public PlayerSeason suarez2015() { return season(1, 2015); }
    public PlayerSeason suarez2016() { return season(1, 2016); }
    public PlayerSeason denis() { return season(2, 2015); }
    public PlayerSeason three() { return season(3, 2015); }
    public PlayerSeason four() { return season(4, 2015); }
    public PlayerSeason zero() { return season(5, 2015); }
    public PlayerSeason six() { return season(6, 2015); }

    public List<PlayerSeason> all() {
        return repo.findAllSeasons();
    }
}
