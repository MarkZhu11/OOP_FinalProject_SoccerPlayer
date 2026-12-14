package com.oopfp.football.repository;

import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.service.xg.LogisticCoefficients;

import java.util.Objects;

/**
 * Creates every repository from the CSV files of one folder (classpath {@code /data} by default). The two big,
 * rarely used files (shots, appearances) are wrapped in lazy repositories.
 */
public class CsvRepositoryFactory implements RepositoryFactory {

    public static final String DEFAULT_FOLDER = "/data";

    private final String folder;
    private final String statFile;
    private final String playerFile;
    private int badRows;

    public CsvRepositoryFactory() {
        this(DEFAULT_FOLDER);
    }

    /** @param folder classpath folder (e.g. "/fixtures") or file-system folder holding the files */
    public CsvRepositoryFactory(String folder) {
        this.folder = Objects.requireNonNull(folder, "folder").replaceAll("/$", "");
        this.statFile = file("stat_definitions.csv");
        this.playerFile = file("player_seasons_all.csv");
    }

    private String file(String name) {
        return folder + "/" + name;
    }

    @Override
    public StatCatalog statCatalog() {
        StatDefinitionCsvLoader l = new StatDefinitionCsvLoader();
        StatCatalog c = new StatCatalog(l.load(statFile));
        badRows += l.badRowCount();
        return c;
    }

    @Override
    public PlayerRepository players(StatCatalog catalog) {
        CsvPlayerRepository repo = new CsvPlayerRepository(new PlayerSeasonCsvLoader(catalog));
        repo.loadFrom(playerFile);
        badRows += repo.badRowCount();
        return repo;
    }

    @Override
    public ShotRepository shots() {
        return new LazyShotRepository(() -> new CsvShotRepository(file("shots.csv.gz"), file("matches.csv")));
    }

    @Override
    public AppearanceRepository appearances() {
        return new LazyAppearanceRepository(() -> new CsvAppearanceRepository(file("player_matches.csv.gz")));
    }

    @Override
    public ModelEstimateRepository estimates() {
        return new CsvModelEstimateRepository(file("player_model_estimates.csv"));
    }

    @Override
    public LogisticCoefficients xgCoefficients() {
        return new XgCoefficientCsvLoader().loadCoefficients(file("xg_logistic_coefficients.csv"));
    }

    @Override
    public int badRowCount() {
        return badRows;
    }
}
