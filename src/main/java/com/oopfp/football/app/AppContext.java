package com.oopfp.football.app;

import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.model.StatKind;
import com.oopfp.football.repository.AppearanceRepository;
import com.oopfp.football.repository.CsvRepositoryFactory;
import com.oopfp.football.repository.DataLoadException;
import com.oopfp.football.repository.ModelEstimateRepository;
import com.oopfp.football.repository.PlayerRepository;
import com.oopfp.football.repository.RepositoryFactory;
import com.oopfp.football.repository.ShotRepository;
import com.oopfp.football.service.ComparisonService;
import com.oopfp.football.service.PercentileTable;
import com.oopfp.football.service.ProfileService;
import com.oopfp.football.service.RadarService;
import com.oopfp.football.service.SearchService;
import com.oopfp.football.service.career.CareerService;
import com.oopfp.football.service.form.FormService;
import com.oopfp.football.service.ranking.RankingService;
import com.oopfp.football.service.scale.Per90Scale;
import com.oopfp.football.service.scale.PerMillionValueScale;
import com.oopfp.football.service.scale.PercentileScale;
import com.oopfp.football.service.scale.ScaleStrategy;
import com.oopfp.football.service.scale.TotalScale;
import com.oopfp.football.service.shortlist.JsonShortlistStore;
import com.oopfp.football.service.shortlist.ShortlistService;
import com.oopfp.football.service.shortlist.ShortlistStore;
import com.oopfp.football.service.shot.FinishingService;
import com.oopfp.football.service.shot.MatchDetailService;
import com.oopfp.football.service.shot.ShotMapService;
import com.oopfp.football.service.similarity.CosineSimilarity;
import com.oopfp.football.service.similarity.EuclideanSimilarity;
import com.oopfp.football.service.similarity.ProfileVector;
import com.oopfp.football.service.similarity.SimilarityModel;
import com.oopfp.football.service.similarity.SimilarityService;
import com.oopfp.football.service.xg.XgModel;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Objects;

/**
 * Composition root: the only class that names the concrete implementations. It gets the data-access objects from
 * a {@link RepositoryFactory}, creates the services and the strategy lists, and puts the {@link FootballAnalytics}
 * facade in front of them. Not a Singleton: tests build one context per data set.
 */
public final class AppContext {

    /** Classpath location of the bundled player file. */
    public static final String PLAYER_SEASONS = "/data/player_seasons_all.csv";

    private final PlayerRepository players;
    private final ShotRepository shots;
    private final AppearanceRepository appearances;
    private final FootballAnalytics analytics;
    private final DatasetProfile profile;
    private final int badRowCount;

    private AppContext(RepositoryFactory data, ShortlistStore shortlistStore, DatasetProfile profile) {
        this.profile = Objects.requireNonNull(profile, "profile");
        StatCatalog catalog = data.statCatalog();
        players = data.players(catalog);
        shots = data.shots();
        appearances = data.appearances();
        ModelEstimateRepository estimates = data.estimates();
        badRowCount = data.badRowCount();

        PercentileTable percentiles = PercentileTable.build(players.findAllSeasons(), catalog);

        // the first entry of each list is the default choice
        List<ScaleStrategy> scales = List.of(new TotalScale(), new Per90Scale(), new PercentileScale(percentiles),
                new PerMillionValueScale());
        // similar players are compared on what they do per 90 (the radar's COUNT axes), not on finishing luck
        List<StatDefinition> styleAxes = catalog.radarAxes().stream()
                .filter(stat -> stat.getKind() == StatKind.COUNT).toList();
        ProfileVector vectors = new ProfileVector(percentiles, styleAxes);
        List<SimilarityModel> similarityModels = List.of(new EuclideanSimilarity(vectors),
                new CosineSimilarity(vectors));
        List<XgModel> xgModels = profile.xgModels(data).all();

        FootballAnalytics.Services services = new FootballAnalytics.Services(catalog, percentiles,
                new SearchService(players), new ProfileService(catalog), new ComparisonService(catalog),
                new RadarService(catalog, percentiles), new SimilarityService(players), new RankingService(players),
                new ShotMapService(shots), new FinishingService(shots, estimates), new MatchDetailService(shots),
                new FormService(appearances), new CareerService(estimates, catalog),
                new ShortlistService(shortlistStore, players, Clock.systemDefaultZone()));
        analytics = new FootballAnalytics(services, scales, similarityModels, xgModels);
    }

    /** Loads the dataset bundled in the jar. @throws com.oopfp.football.repository.DataLoadException if a file is missing */
    public static AppContext bundled() {
        return create(new CsvRepositoryFactory(), JsonShortlistStore.inUserHome());
    }

    /** Opens a snapshot folder described by {@code profile} (merged or Sofascore). */
    public static AppContext open(Path folder, DatasetProfile profile) {
        return new AppContext(new CsvRepositoryFactory(realPath(folder).toString()), profile.shortlistStore(),
                profile);
    }

    /** Any data family and shortlist store; used by the tests. */
    public static AppContext create(RepositoryFactory data, ShortlistStore shortlistStore) {
        return new AppContext(data, shortlistStore, DatasetProfile.BUNDLED);
    }

    private static Path realPath(Path folder) {
        try {
            return folder.toRealPath();
        } catch (IOException e) {
            throw new DataLoadException("Cannot open dataset " + folder, e);
        }
    }

    /** The single entry point for the user interface. */
    public FootballAnalytics analytics() {
        return analytics;
    }

    public DatasetProfile profile() {
        return profile;
    }

    /** Rows skipped while loading. */
    public int badRowCount() {
        return badRowCount;
    }

    public PlayerRepository players() {
        return players;
    }

    public ShotRepository shots() {
        return shots;
    }

    public AppearanceRepository appearances() {
        return appearances;
    }
}
