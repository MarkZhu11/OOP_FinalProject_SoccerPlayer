package com.oopfp.football.service;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Role;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.SeasonData;
import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.model.StatOrigin;
import com.oopfp.football.model.StatsLevel;
import com.oopfp.football.service.scale.PercentileScale;
import com.oopfp.football.service.scale.Per90Scale;
import com.oopfp.football.service.scale.TotalScale;
import com.oopfp.football.support.Fixtures;
import com.oopfp.football.service.scale.PerMillionValueScale;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 3.3 Scales and percentiles. Peers (qualified 2015-16 strikers): Suárez 1.00, Three 0.90, Six 0.72 goals per 90. */
class ScaleAndPercentileTest {

    private final Fixtures fx = new Fixtures();
    private final StatDefinition goals = fx.stat("goals");

    @Test
    @DisplayName("SC-01 TotalScale goals of Suárez 2015-16: 30.0")
    void total() {
        assertEquals(30.0, new TotalScale().apply(fx.suarez2015(), goals).getAsDouble());
    }

    @Test
    @DisplayName("SC-02 Per90Scale goals of Suárez 2015-16 (30 in 2700 min): 1.00")
    void per90() {
        assertEquals(1.0, new Per90Scale().apply(fx.suarez2015(), goals).getAsDouble(), 1e-9);
    }

    @Test
    @DisplayName("SC-03 Per90Scale count stat with 0 minutes: empty, no exception")
    void per90ZeroMinutes() {
        assertTrue(new Per90Scale().apply(fx.zero(), goals).isEmpty());
    }

    @Test
    @DisplayName("SC-04 Per90Scale pass_completion_pct (a ratio): unchanged")
    void per90LeavesRatios() {
        assertEquals(75.0, new Per90Scale().apply(fx.suarez2015(), fx.stat("pass_completion_pct")).getAsDouble());
    }

    @Test
    @DisplayName("SC-05 PercentileTable goals of the three qualified strikers: 100, 50, 0")
    void percentiles() {
        assertEquals(100.0, fx.percentiles.percentile(fx.suarez2015(), goals).getAsDouble(), 1e-9);
        assertEquals(50.0, fx.percentiles.percentile(fx.three(), goals).getAsDouble(), 1e-9);
        assertEquals(0.0, fx.percentiles.percentile(fx.six(), goals).getAsDouble(), 1e-9);
    }

    @Test
    @DisplayName("SC-06 PercentileTable Striker Four (899 minutes): empty")
    void notQualifiedHasNoPercentile() {
        assertTrue(fx.percentiles.percentile(fx.four(), goals).isEmpty());
    }

    @Test
    @DisplayName("SC-07 PercentileTable Denis Suárez, the only Attacking Mid: empty")
    void tooFewPeers() {
        assertTrue(fx.percentiles.percentile(fx.denis(), goals).isEmpty());
    }

    @Test
    @DisplayName("SC-08 PercentileTable aerials_lost, lower is better: the lowest value gets 100")
    void lowerIsBetter() {
        StatDefinition lost = fx.stat("aerials_lost"); // per 90: Suárez 0.67, Three 0.90, Six 1.125
        assertEquals(100.0, fx.percentiles.percentile(fx.suarez2015(), lost).getAsDouble(), 1e-9);
        assertEquals(50.0, fx.percentiles.percentile(fx.three(), lost).getAsDouble(), 1e-9);
        assertEquals(0.0, fx.percentiles.percentile(fx.six(), lost).getAsDouble(), 1e-9);
    }

    @Test
    @DisplayName("SC-08b higherIsBetter: aerials_lost is lower-is-better on Total but higher-is-better as a percentile")
    void scaleDecidesDirection() {
        StatDefinition lost = fx.stat("aerials_lost");
        assertFalse(new TotalScale().higherIsBetter(lost));
        assertTrue(new PercentileScale(fx.percentiles).higherIsBetter(lost));
        assertTrue(new TotalScale().higherIsBetter(goals));
    }

    @Test
    @DisplayName("SC-09 PercentileScale the basic 2016-17 row: empty for every event stat")
    void basicSeasonHasNoPercentile() {
        PercentileScale scale = new PercentileScale(fx.percentiles);
        for (String key : List.of("xa", "key_passes", "aerials_lost", "tackles_won", "pass_completion_pct")) {
            assertTrue(scale.apply(fx.suarez2016(), fx.stat(key)).isEmpty(), key);
        }
    }

    @Test
    @DisplayName("SC-10 name(): \"Total\", \"Per 90\", \"Percentile\"")
    void names() {
        assertEquals("Total", new TotalScale().name());
        assertEquals("Per 90", new Per90Scale().name());
        assertEquals("Percentile", new PercentileScale(fx.percentiles).name());
    }

    @Test
    void percentilesUseTheSourceOfEachMetric() {
        PlayerSeason one = seasonWithGoals(90, 8.0, StatOrigin.STATSBOMB);
        PlayerSeason peer = seasonWithGoals(91, 5.0, StatOrigin.STATSBOMB);
        PlayerSeason otherSource = seasonWithGoals(92, 20.0, StatOrigin.SOFASCORE);
        PercentileTable table = PercentileTable.build(List.of(one, peer, otherSource), new StatCatalog(List.of(goals)));
        assertEquals(100.0, table.percentile(one, goals).orElseThrow());
        assertEquals(0.0, table.percentile(peer, goals).orElseThrow());
        assertTrue(table.percentile(otherSource, goals).isEmpty());
    }

    @Test
    void mixedSeasonUsesPlayingTimeFromTheMetricSource() {
        StatDefinition expectedAssists = fx.stat("xa");
        StatDefinition aerials = fx.stat("aerials_lost");
        PlayerSeason season = PlayerSeason.create(new Player(93, "Mixed Season", null),
                new SeasonData("Club", Competition.BUNDESLIGA, Season.of(2023), Role.STRIKER, null,
                        20, 20, 1800, null, StatsLevel.OPTA,
                        Map.of("goals", 20.0, "xa", 20.0, "aerials_lost", 20.0),
                        Map.of("goals", StatOrigin.TRANSFERMARKT, "xa", StatOrigin.OPTA_MODEL,
                                "aerials_lost", StatOrigin.OPTA),
                        Map.of(StatOrigin.OPTA, 1620, StatOrigin.OPTA_MODEL, 1710)));

        assertEquals(1.0, season.valuePer90(goals).orElseThrow(), 1e-9);
        assertEquals(20.0 / 19, season.valuePer90(expectedAssists).orElseThrow(), 1e-9);
        assertEquals(20.0 / 18, season.valuePer90(aerials).orElseThrow(), 1e-9);
    }

    private static PlayerSeason seasonWithGoals(int id, double goals, StatOrigin origin) {
        return PlayerSeason.create(new Player(id, "Test " + id, null),
                new SeasonData("Club", Competition.BUNDESLIGA, Season.of(2015), Role.STRIKER, null,
                        20, 20, 1800, null, StatsLevel.EVENT_PROVIDER_XG,
                        Map.of("goals", goals), Map.of("goals", origin), Map.of(origin, 1800)));
    }

    @Test
    @DisplayName("SC-11 PerMillionValueScale goals of Suárez 2015-16 (30 goals, €10m): 3.0 per €1m")
    void perMillionValue() {
        PerMillionValueScale s = new PerMillionValueScale();
        assertEquals(3.0, s.apply(fx.suarez2015(), fx.stat("goals")).getAsDouble(), 1e-9);
        assertEquals("Per €1m value", s.name());
    }

    @Test
    @DisplayName("SC-12 PerMillionValueScale a ratio statistic or a season without market value: empty")
    void perMillionValueEmpty() {
        PerMillionValueScale s = new PerMillionValueScale();
        assertTrue(s.apply(fx.suarez2015(), fx.stat("pass_completion_pct")).isEmpty());
        for (PlayerSeason ps : fx.all()) {
            if (ps.getMarketValueEur().isEmpty()) {
                assertTrue(s.apply(ps, fx.stat("goals")).isEmpty(), ps.toString());
            }
        }
    }
}
