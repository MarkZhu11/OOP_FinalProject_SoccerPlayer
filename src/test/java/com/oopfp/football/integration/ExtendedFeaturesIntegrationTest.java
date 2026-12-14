package com.oopfp.football.integration;

import com.oopfp.football.app.AppContext;
import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.filter.Filter;
import com.oopfp.football.filter.PlayerFilterBuilder;
import com.oopfp.football.model.Appearance;
import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Role;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.shot.DataSource;
import com.oopfp.football.model.shot.Match;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.repository.CsvRepositoryFactory;
import com.oopfp.football.repository.LazyAppearanceRepository;
import com.oopfp.football.repository.LazyShotRepository;
import com.oopfp.football.service.career.Career;
import com.oopfp.football.service.career.CareerPoint;
import com.oopfp.football.service.ranking.Ranking;
import com.oopfp.football.service.ranking.RatingPresets;
import com.oopfp.football.service.ranking.RatingWeights;
import com.oopfp.football.service.shot.FinishingReport;
import com.oopfp.football.service.shot.FinishingVerdict;
import com.oopfp.football.service.shot.ShotMap;
import com.oopfp.football.service.shot.XgRace;
import com.oopfp.football.service.xg.XgModel;
import com.oopfp.football.support.InMemoryShortlistStore;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 5.2: the phase-4 features on the shipped dataset (values checked on 2026-12-04). */
@Tag("integration")
class ExtendedFeaturesIntegrationTest {

    private static AppContext ctx;
    private static FootballAnalytics f;
    private static Player suarez;
    private static PlayerSeason suarez15;
    private static PlayerSeason messi17;

    @BeforeAll
    static void load() {
        ctx = AppContext.create(new CsvRepositoryFactory(), new InMemoryShortlistStore());
        f = ctx.analytics();
        suarez = ctx.players().findById(44352).orElseThrow();
        suarez15 = season(suarez, Competition.LA_LIGA, 2015);
        messi17 = season(ctx.players().findById(28003).orElseThrow(), Competition.LA_LIGA, 2017);
    }

    private static PlayerSeason season(Player p, Competition c, int year) {
        return p.getSeasons().stream().filter(ps -> ps.getCompetition() == c && ps.getSeason().startYear() == year)
                .findFirst().orElseThrow();
    }

    private static XgModel model(String name) {
        return f.xgModels().stream().filter(m -> m.name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("IT-10 Proxy: right after start-up neither shots nor appearances are loaded; the first shot map loads them in < 3 s")
    void lazyLoading() {
        AppContext fresh = AppContext.create(new CsvRepositoryFactory(), new InMemoryShortlistStore());
        assertFalse(((LazyShotRepository) fresh.shots()).isLoaded());
        assertFalse(((LazyAppearanceRepository) fresh.appearances()).isLoaded());
        long t0 = System.nanoTime();
        fresh.analytics().shotMap(suarez15, fresh.analytics().xgModels().get(0), Filter.all());
        assertTrue((System.nanoTime() - t0) / 1e9 < 3.0);
        assertTrue(((LazyShotRepository) fresh.shots()).isLoaded());
        assertFalse(((LazyAppearanceRepository) fresh.appearances()).isLoaded());
    }

    @Test
    @DisplayName("IT-11 Suárez 2015-16 shot map: 139 shots, 40 goals; xG 26.7 (Model v2), 27.5 (StatsBomb), 25.3 (Logistic v1)")
    void suarezShotMap() {
        Map<String, Double> xg = Map.of("Model v2", 26.7, "StatsBomb xG", 27.5, "Logistic v1", 25.3);
        for (XgModel m : f.xgModels()) {
            ShotMap map = f.shotMap(suarez15, m, Filter.all());
            assertEquals(139, map.summary().shots());
            assertEquals(40, map.summary().goals());
            assertEquals(xg.get(m.name()), map.summary().xg(), 0.05, m.name());
        }
    }

    @Test
    @DisplayName("IT-12 shots per player-season match the dataset's shots column (>= 99.5% equal, all within 2)")
    void shotsAgreeWithSeasons() {
        int n = 0, equal = 0;
        for (PlayerSeason ps : ctx.players().findAllSeasons()) {
            if (!ps.hasEventData()) {
                continue;
            }
            n++;
            int count = ctx.shots().findByPlayerSeason(ps.getPlayer().getId(), ps.getCompetition(), ps.getSeason()).size();
            double column = ps.value(ctx.analytics().catalog().get("shots")).orElseThrow();
            assertTrue(Math.abs(count - column) <= 2, ps.label());
            equal += count == (int) column ? 1 : 0;
        }
        assertEquals(4815, n);
        assertTrue(equal >= 0.995 * n, equal + " of " + n);
    }

    @Test
    @DisplayName("IT-13 calibration: non-penalty goals / xG = 1.00 for Model v2 and Logistic v1 on each source, 1.04 for StatsBomb xG")
    void calibration() {
        Map<DataSource, Map<String, double[]>> acc = new EnumMap<>(DataSource.class);
        for (Match m : ctx.shots().findAllMatches()) {
            for (Shot s : ctx.shots().findByMatch(m.id())) {
                if (s.isPenalty()) {
                    continue;
                }
                for (XgModel x : f.xgModels()) {
                    x.xg(s).ifPresent(v -> {
                        double[] d = acc.computeIfAbsent(s.getSource(), k -> new java.util.HashMap<>())
                                .computeIfAbsent(x.name(), k -> new double[2]);
                        d[0] += s.isGoal() ? 1 : 0;
                        d[1] += v;
                    });
                }
            }
        }
        for (DataSource src : List.of(DataSource.STATSBOMB, DataSource.WYSCOUT)) {
            assertEquals(1.0, ratio(acc, src, "Model v2"), 0.01, src + " v2");
            assertEquals(1.0, ratio(acc, src, "Logistic v1"), 0.01, src + " v1");
        }
        assertEquals(1.039, ratio(acc, DataSource.STATSBOMB, "StatsBomb xG"), 0.005);
        assertFalse(acc.get(DataSource.WYSCOUT).containsKey("StatsBomb xG"), "Wyscout has no provider xG");
    }

    private static double ratio(Map<DataSource, Map<String, double[]>> acc, DataSource s, String model) {
        double[] d = acc.get(s).get(model);
        return d[0] / d[1];
    }

    @Test
    @DisplayName("IT-14 every StatsBomb match: goals from shots never exceed the final score")
    void goalsWithinScore() {
        int checked = 0;
        for (Match m : ctx.shots().findAllMatches()) {
            if (m.homeScore().isEmpty()) {
                continue;
            }
            XgRace r = f.matchDetail(m.id(), f.xgModels().get(0), Filter.all());
            assertTrue(r.homeGoals() <= m.homeScore().getAsInt() && r.awayGoals() <= m.awayScore().getAsInt(), m.label());
            checked++;
        }
        assertEquals(1554, checked);
    }

    @Test
    @DisplayName("IT-15 Messi 2017-18 finishing: 189 non-penalty shots, 32 goals, xG 22.1 (v2), verdict ABOVE, skill 1.095; StatsBomb xG cannot value Wyscout shots")
    void messiFinishing() {
        FinishingReport r = f.finishing(messi17, model("Model v2"));
        assertEquals(189, r.nonPenalty().shots());
        assertEquals(32, r.nonPenalty().goals());
        assertEquals(22.1, r.nonPenalty().xg(), 0.05);
        assertEquals(FinishingVerdict.ABOVE, r.verdict());
        assertEquals(1.095, r.finishingSkill().getAsDouble(), 1e-9);
        assertEquals(189, f.finishing(messi17, model("StatsBomb xG")).nonPenalty().unvalued());
    }

    @Test
    @DisplayName("IT-16 Suárez 2015-16 form: league goals 40 and npxG 23.73 over the match-by-match rows")
    void form() {
        List<Appearance> apps = ctx.appearances().findByPlayerSeason(44352, Season.of(2015));
        assertEquals(40, apps.stream().filter(a -> a.competition() == Competition.LA_LIGA).mapToInt(Appearance::goals).sum());
        assertEquals(23.73, apps.stream().filter(Appearance::hasEventData).mapToDouble(Appearance::npXg).sum(), 0.01);
        assertEquals(7, f.formMetrics(suarez, Season.of(2015)).size());
        assertEquals(4, f.formMetrics(suarez, Season.of(2020)).size());
    }

    @Test
    @DisplayName("IT-17 Suárez career: 2015-16 measured npxG 23.73; 2016-17 estimated (about 21); Season objects shared with shots (Flyweight)")
    void career() {
        Career c = f.career(suarez);
        CareerPoint y15 = c.league().stream().filter(p -> p.season().startYear() == 2015).findFirst().orElseThrow();
        CareerPoint y16 = c.league().stream().filter(p -> p.season().startYear() == 2016).findFirst().orElseThrow();
        assertEquals(23.73, y15.npXg().getAsDouble(), 0.01);
        assertFalse(y15.npXgEstimated());
        assertTrue(y16.npXgEstimated());
        assertEquals(21.2, y16.npXg().getAsDouble(), 1.0);
        Shot first = ctx.shots().findByPlayerSeason(44352, Competition.LA_LIGA, Season.of(2015)).get(0);
        assertSame(suarez15.getSeason(), first.getSeason());
    }

    @Test
    @DisplayName("IT-18 rank npxG per 90, qualified strikers 2015-16: Benzema, Higuaín, Suárez")
    void ranking() {
        Ranking r = f.rank(ctx.analytics().catalog().get("np_xg"), ctx.analytics().scales().get(1),
                new PlayerFilterBuilder().roles(Role.STRIKER).season(Season.of(2015)).qualifiedOnly().build(), 3);
        assertEquals(List.of("Karim Benzema", "Gonzalo Higuaín", "Luis Suárez"),
                r.entries().stream().map(e -> e.season().getPlayer().getName()).toList());
    }

    @Test
    @DisplayName("IT-19 every preset rates the 464 qualified event seasons of 2015-16; Suárez is top 10 as Poacher")
    void presets() {
        Filter<PlayerSeason> f15 = new PlayerFilterBuilder().season(Season.of(2015)).qualifiedOnly().eventDataOnly().build();
        for (RatingWeights w : RatingPresets.all()) {
            assertEquals(464, f.rankByRating(w, f15, 10).candidates(), w.name());
        }
        Ranking poacher = f.rankByRating(RatingPresets.POACHER, f15, 10);
        assertTrue(poacher.entryOf(suarez15).isPresent());
        assertEquals(464, f.rankChanges(RatingPresets.POACHER, RatingPresets.PLAYMAKER, f15).size());
    }
}
