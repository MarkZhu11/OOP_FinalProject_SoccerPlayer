package com.oopfp.football.ranking;

import com.oopfp.football.filter.Filter;
import com.oopfp.football.filter.PlayerFilterBuilder;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Role;
import com.oopfp.football.model.StatCategory;
import com.oopfp.football.service.ranking.RankChange;
import com.oopfp.football.service.ranking.Ranking;
import com.oopfp.football.service.ranking.RankingService;
import com.oopfp.football.service.ranking.RatingModel;
import com.oopfp.football.service.ranking.RatingPresets;
import com.oopfp.football.service.ranking.RatingWeights;
import com.oopfp.football.service.ranking.WeightedRatingModel;
import com.oopfp.football.service.scale.PercentileScale;
import com.oopfp.football.service.scale.Per90Scale;
import com.oopfp.football.service.scale.TotalScale;
import com.oopfp.football.support.Fixtures;
import com.oopfp.football.support.InMemoryPlayerRepository;
import com.oopfp.football.support.SeasonBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 3.12 UC12 Rank Players, UC13 filters, UC14 rating weights. Fixture goals: Suárez 30, Six 16, Four 12, Three 9, Denis 3. */
class RankingTest {

    private final Fixtures fx = new Fixtures();
    private final RankingService ranking = new RankingService(fx.repo);
    private final Filter<PlayerSeason> season2015 = new PlayerFilterBuilder().season(com.oopfp.football.model.Season.of(2015)).build();

    private static List<String> names(Ranking r) {
        return r.entries().stream().map(e -> e.season().getPlayer().getName()).toList();
    }

    @Test
    @DisplayName("RK-01 goals Total, 2015-16: Suárez, Six, Four, Three, Denis, Zero; limit 3 keeps the top 3; candidates = 6")
    void total() {
        Ranking r = ranking.rank(fx.stat("goals"), new TotalScale(), season2015, 3);
        assertEquals(List.of("Luis Suárez", "Striker Six", "Striker Four"), names(r));
        assertEquals(6, r.candidates());
        assertEquals("Goals (Total)", r.title());
    }

    @Test
    @DisplayName("RK-02 lower-is-better (aerials lost) ranks the lowest first in Per 90, but highest percentile first in Percentile")
    void direction() {
        Filter<PlayerSeason> strikers = new PlayerFilterBuilder().roles(Role.STRIKER).qualifiedOnly().build();
        Ranking per90 = ranking.rank(fx.stat("aerials_lost"), new Per90Scale(), strikers, 10);
        double first = per90.entries().get(0).value();
        assertTrue(per90.entries().stream().allMatch(e -> e.value() >= first));
        Ranking pct = ranking.rank(fx.stat("aerials_lost"), new PercentileScale(fx.percentiles), strikers, 10);
        assertEquals(100.0, pct.entries().get(0).value());
        assertEquals(per90.entries().get(0).season(), pct.entries().get(0).season());
    }

    @Test
    @DisplayName("RK-03 UC13: Striker + qualified filter leaves Suárez, Six, Three; equal values share a rank")
    void filterAndTies() {
        Ranking r = ranking.rank(fx.stat("goals"), new TotalScale(),
                season2015.and(new PlayerFilterBuilder().roles(Role.STRIKER).qualifiedOnly().build()), 10);
        assertEquals(List.of("Luis Suárez", "Striker Six", "Striker Three"), names(r));
        PlayerSeason a = SeasonBuilder.aSeason().player(1, "A").value("goals", 5).build();
        PlayerSeason b = SeasonBuilder.aSeason().player(2, "B").value("goals", 5).build();
        PlayerSeason c = SeasonBuilder.aSeason().player(3, "C").value("goals", 3).build();
        Ranking tie = new RankingService(new InMemoryPlayerRepository(List.of(c, b, a)))
                .rank(fx.stat("goals"), new TotalScale(), Filter.all(), 10);
        assertEquals(List.of(1, 1, 3), tie.entries().stream().map(e -> e.rank()).toList());
        assertEquals(List.of("A", "B", "C"), names(tie));
        assertThrows(IllegalArgumentException.class, () -> ranking.rank(fx.stat("goals"), new TotalScale(), season2015, 0));
    }

    @Test
    @DisplayName("RK-04 weights outside 0.5-3.0 or for a non-profile group are rejected; shares sum to 1")
    void weights() {
        assertThrows(IllegalArgumentException.class,
                () -> new RatingWeights.Builder("x").weight(StatCategory.SCORING, 0.4));
        assertThrows(IllegalArgumentException.class,
                () -> new RatingWeights.Builder("x").weight(StatCategory.SCORING, 3.1));
        assertThrows(IllegalArgumentException.class,
                () -> new RatingWeights.Builder("x").weight(StatCategory.DISCIPLINE, 1.0));
        for (RatingWeights w : RatingPresets.all()) {
            assertEquals(1.0, w.shares().values().stream().mapToDouble(Double::doubleValue).sum(), 1e-12, w.name());
        }
        assertEquals(3.0 / 6.5, RatingPresets.POACHER.share(StatCategory.SCORING), 1e-12);
    }

    @Test
    @DisplayName("RK-05 Prototype: toBuilder() copies a preset; changing the copy leaves the preset unchanged")
    void prototype() {
        RatingWeights mine = RatingPresets.POACHER.toBuilder().name("My poacher").weight(StatCategory.AERIAL, 3.0).build();
        assertEquals(3.0, mine.raw(StatCategory.AERIAL));
        assertEquals(1.5, RatingPresets.POACHER.raw(StatCategory.AERIAL));
        assertEquals(RatingPresets.POACHER.raw(StatCategory.SCORING), mine.raw(StatCategory.SCORING));
        assertEquals(RatingPresets.POACHER, RatingPresets.forRole(Role.STRIKER));
        assertEquals(RatingPresets.PLAYMAKER, RatingPresets.forRole(Role.ATTACKING_MID));
    }

    @Test
    @DisplayName("RK-06 rating: group score = mean percentile of the group; basic or unqualified seasons are not rated")
    void rating() {
        WeightedRatingModel m = new WeightedRatingModel(RatingPresets.BALANCED, fx.percentiles, fx.catalog);
        Map<StatCategory, Double> g = m.groupScores(fx.suarez2015());
        assertEquals(100.0, g.get(StatCategory.SCORING));
        assertEquals(100.0, g.get(StatCategory.CREATING));
        assertEquals(0.0, g.get(StatCategory.DEFENDING));
        assertFalse(g.containsKey(StatCategory.PASSING), "no passing statistic in the fixture");
        assertTrue(m.score(fx.suarez2016()).isEmpty());
        assertTrue(m.score(fx.four()).isEmpty());
        double score = m.score(fx.suarez2015()).getAsDouble();
        assertTrue(score > 0 && score < 100);
    }

    @Test
    @DisplayName("RK-07 UC14: a defending-heavy setting moves Striker Three up and Suárez down; RankChange > 0 = moved up")
    void rankChanges() {
        RatingModel scorer = new WeightedRatingModel(new RatingWeights.Builder("scorer")
                .weight(StatCategory.SCORING, 3).weight(StatCategory.DEFENDING, 0.5).build(), fx.percentiles, fx.catalog);
        RatingModel defender = new WeightedRatingModel(new RatingWeights.Builder("defender")
                .weight(StatCategory.SCORING, 0.5).weight(StatCategory.CREATING, 0.5).weight(StatCategory.DEFENDING, 3)
                .build(), fx.percentiles, fx.catalog);
        List<RankChange> changes = ranking.compare(scorer, defender, Filter.all());
        RankChange three = changes.stream().filter(c -> c.season() == fx.three()).findFirst().orElseThrow();
        RankChange suarez = changes.stream().filter(c -> c.season() == fx.suarez2015()).findFirst().orElseThrow();
        assertTrue(three.change() > 0);
        assertTrue(suarez.change() < 0);
        assertEquals(1, ranking.rank(defender, Filter.all(), 1).entries().size());
    }
}
