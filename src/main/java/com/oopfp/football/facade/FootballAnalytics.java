package com.oopfp.football.facade;

import com.oopfp.football.filter.Filter;
import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.service.ComparisonResult;
import com.oopfp.football.service.ComparisonService;
import com.oopfp.football.service.PercentileTable;
import com.oopfp.football.service.PlayerProfile;
import com.oopfp.football.service.ProfileService;
import com.oopfp.football.service.RadarData;
import com.oopfp.football.service.RadarService;
import com.oopfp.football.service.SearchService;
import com.oopfp.football.service.career.Career;
import com.oopfp.football.service.career.CareerAlignment;
import com.oopfp.football.service.career.CareerComparison;
import com.oopfp.football.service.career.CareerService;
import com.oopfp.football.service.export.Table;
import com.oopfp.football.service.export.TableExporter;
import com.oopfp.football.service.form.FormMetric;
import com.oopfp.football.service.form.FormSeries;
import com.oopfp.football.service.form.FormService;
import com.oopfp.football.service.ranking.MetricPoint;
import com.oopfp.football.service.ranking.RankChange;
import com.oopfp.football.service.ranking.Ranking;
import com.oopfp.football.service.ranking.RankingService;
import com.oopfp.football.service.ranking.RatingPresets;
import com.oopfp.football.service.ranking.RatingWeights;
import com.oopfp.football.service.ranking.WeightedRatingModel;
import com.oopfp.football.service.scale.ScaleStrategy;
import com.oopfp.football.service.shortlist.ShortlistEntry;
import com.oopfp.football.service.shortlist.ShortlistService;
import com.oopfp.football.service.shot.FinishingReport;
import com.oopfp.football.service.shot.FinishingService;
import com.oopfp.football.service.shot.MatchDetailService;
import com.oopfp.football.service.shot.ShotMap;
import com.oopfp.football.service.shot.ShotMapService;
import com.oopfp.football.service.shot.XgRace;
import com.oopfp.football.service.similarity.SimilarPlayer;
import com.oopfp.football.service.similarity.SimilarityModel;
import com.oopfp.football.service.similarity.SimilarityService;
import com.oopfp.football.service.xg.XgModel;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * The single entry point the user interface calls for every use case. Each method hands the call to
 * the one service responsible; the facade itself holds no business logic.
 */
public class FootballAnalytics {

    /** The services behind the facade, created by AppContext. */
    public record Services(StatCatalog catalog, PercentileTable percentiles, SearchService search,
                           ProfileService profile, ComparisonService comparison, RadarService radar,
                           SimilarityService similarity, RankingService ranking, ShotMapService shotMaps,
                           FinishingService finishing, MatchDetailService matches, FormService form,
                           CareerService careers, ShortlistService shortlist) {
    }

    /** Fewest players a comparison table needs (UC4). */
    public static final int MIN_COMPARED_PLAYERS = ComparisonService.MIN_PLAYERS;
    /** Fewest letters a name search needs (UC6). */
    public static final int MIN_QUERY_LENGTH = SearchService.MIN_QUERY_LENGTH;

    private final Services s;
    private final List<ScaleStrategy> scales;
    private final List<SimilarityModel> similarityModels;
    private final List<XgModel> xgModels;

    public FootballAnalytics(Services services, List<ScaleStrategy> scales, List<SimilarityModel> similarityModels,
                             List<XgModel> xgModels) {
        this.s = Objects.requireNonNull(services, "services");
        this.scales = List.copyOf(scales);
        this.similarityModels = List.copyOf(similarityModels);
        this.xgModels = List.copyOf(xgModels);
    }

    // choices offered to the user
    public List<ScaleStrategy> scales() {
        return scales;
    }

    public List<SimilarityModel> similarityModels() {
        return similarityModels;
    }

    public List<XgModel> xgModels() {
        return xgModels;
    }

    public List<RatingWeights> ratingPresets() {
        return RatingPresets.all();
    }

    public StatCatalog catalog() {
        return s.catalog();
    }

    // one player
    public List<Player> search(String query) {
        return s.search().search(query);
    }

    public PlayerProfile profile(PlayerSeason ps, ScaleStrategy scale) {
        return s.profile().buildProfile(ps, scale);
    }

    public FormSeries form(Player p, Season season, FormMetric metric) {
        return s.form().form(p, season, metric, FormService.DEFAULT_WINDOW);
    }

    public List<FormMetric> formMetrics(Player p, Season season) {
        return s.form().availableMetrics(p, season);
    }

    public Career career(Player p) {
        return s.careers().career(p);
    }

    public FinishingReport finishing(PlayerSeason ps, XgModel model) {
        return s.finishing().analyse(ps, model);
    }

    // compare
    public ComparisonResult compare(List<PlayerSeason> players, ScaleStrategy scale) {
        return s.comparison().compare(players, scale);
    }

    public RadarData radar(List<PlayerSeason> players) {
        return s.radar().build(players);
    }

    public CareerComparison compareCareers(Player a, Player b, CareerAlignment alignment) {
        return s.careers().compare(a, b, alignment);
    }

    // rank and find
    public Ranking rank(StatDefinition stat, ScaleStrategy scale, Filter<PlayerSeason> filter, int limit) {
        return s.ranking().rank(stat, scale, filter, limit);
    }

    /** A rating model for these weights (a preset or the user's own). */
    public WeightedRatingModel ratingModel(RatingWeights weights) {
        return new WeightedRatingModel(weights, s.percentiles(), s.catalog());
    }

    public Ranking rankByRating(RatingWeights weights, Filter<PlayerSeason> filter, int limit) {
        return s.ranking().rank(ratingModel(weights), filter, limit);
    }

    public List<RankChange> rankChanges(RatingWeights from, RatingWeights to, Filter<PlayerSeason> filter) {
        return s.ranking().compare(ratingModel(from), ratingModel(to), filter);
    }

    public List<SimilarPlayer> similar(PlayerSeason ps, SimilarityModel model, int n) {
        return s.similarity().findSimilar(ps, model, n);
    }

    /** Both statistics for every matching player-season that has the two values (UC3). */
    public List<MetricPoint> metricPairs(StatDefinition x, StatDefinition y, ScaleStrategy scale,
                                         Filter<PlayerSeason> filter) {
        return s.ranking().metricPairs(x, y, scale, filter);
    }

    public boolean canFindSimilar(PlayerSeason ps) {
        return SimilarityService.canFindSimilar(ps);
    }

    // shots
    public ShotMap shotMap(PlayerSeason ps, XgModel model, Filter<Shot> filter) {
        return s.shotMaps().shotMap(ps, model, filter);
    }

    public List<Shot> recordedShots(PlayerSeason ps) {
        return s.shotMaps().recordedShots(ps);
    }

    public XgRace matchDetail(long matchId, XgModel model, Filter<Shot> filter) {
        return s.matches().race(matchId, model, filter);
    }

    // shortlist and export
    public boolean addToShortlist(Player p) {
        return s.shortlist().add(p);
    }

    public boolean removeFromShortlist(Player p) {
        return s.shortlist().remove(p);
    }

    public boolean isOnShortlist(Player p) {
        return s.shortlist().contains(p);
    }

    public boolean isShortlistFull() {
        return s.shortlist().isFull();
    }

    public List<ShortlistEntry> shortlistEntries() {
        return s.shortlist().entries();
    }

    public List<Player> shortlistPlayers() {
        return s.shortlist().players();
    }

    public void export(Table table, TableExporter exporter, Path file) throws IOException {
        exporter.writeTo(table, file);
    }
}
