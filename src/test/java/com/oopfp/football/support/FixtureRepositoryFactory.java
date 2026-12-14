package com.oopfp.football.support;

import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.repository.AppearanceRepository;
import com.oopfp.football.repository.CsvAppearanceRepository;
import com.oopfp.football.repository.CsvModelEstimateRepository;
import com.oopfp.football.repository.CsvPlayerRepository;
import com.oopfp.football.repository.CsvShotRepository;
import com.oopfp.football.repository.LazyAppearanceRepository;
import com.oopfp.football.repository.LazyShotRepository;
import com.oopfp.football.repository.ModelEstimateRepository;
import com.oopfp.football.repository.PlayerRepository;
import com.oopfp.football.repository.PlayerSeasonCsvLoader;
import com.oopfp.football.repository.RepositoryFactory;
import com.oopfp.football.repository.ShotRepository;
import com.oopfp.football.repository.StatDefinitionCsvLoader;
import com.oopfp.football.repository.XgCoefficientCsvLoader;
import com.oopfp.football.service.xg.LogisticCoefficients;

/**
 * Abstract Factory, test family: the same six products as {@code CsvRepositoryFactory}, made from the small
 * hand-written files (plus the real statistic definitions) in {@code src/test/resources/fixtures}. Passing it to {@code AppContext.create} runs the whole
 * program (every service and the facade) on a few rows whose answers can be worked out by hand.
 */
public class FixtureRepositoryFactory implements RepositoryFactory {

    private static final String DIR = "/fixtures/";
    private int badRows;

    @Override
    public StatCatalog statCatalog() {
        StatDefinitionCsvLoader l = new StatDefinitionCsvLoader();
        // the 51 definitions are reference data, not player data: every service may ask for any of them
        StatCatalog c = new StatCatalog(l.load("/data/stat_definitions.csv"));
        badRows += l.badRowCount();
        return c;
    }

    @Override
    public PlayerRepository players(StatCatalog catalog) {
        CsvPlayerRepository repo = new CsvPlayerRepository(new PlayerSeasonCsvLoader(catalog));
        repo.loadFrom(DIR + "players_small.csv");
        badRows += repo.badRowCount();
        return repo;
    }

    @Override
    public ShotRepository shots() {
        return new LazyShotRepository(() -> new CsvShotRepository(DIR + "shots_small.csv", DIR + "matches_small.csv"));
    }

    @Override
    public AppearanceRepository appearances() {
        return new LazyAppearanceRepository(() -> new CsvAppearanceRepository(DIR + "player_matches_small.csv"));
    }

    @Override
    public ModelEstimateRepository estimates() {
        return new CsvModelEstimateRepository(DIR + "model_estimates_small.csv");
    }

    @Override
    public LogisticCoefficients xgCoefficients() {
        return new XgCoefficientCsvLoader().loadCoefficients(DIR + "xg_logistic_coefficients.csv");
    }

    @Override
    public int badRowCount() {
        return badRows;
    }
}
