package com.oopfp.football.repository;

import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.service.xg.LogisticCoefficients;

/**
 * Creates the whole set of data-access objects the app needs, so they always come from the same place
 * (the CSV files, or the test fixtures). AppContext never names a concrete repository class.
 */
public interface RepositoryFactory {

    StatCatalog statCatalog();

    PlayerRepository players(StatCatalog catalog);

    ShotRepository shots();

    AppearanceRepository appearances();

    ModelEstimateRepository estimates();

    LogisticCoefficients xgCoefficients();

    /** Rows skipped by the loaders that have run so far (logged at startup). */
    int badRowCount();
}
