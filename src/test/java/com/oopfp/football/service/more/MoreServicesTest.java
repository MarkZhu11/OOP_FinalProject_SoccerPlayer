package com.oopfp.football.service.more;

import com.oopfp.football.filter.Filter;
import com.oopfp.football.model.Availability;
import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Role;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.SeasonData;
import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.model.StatCategory;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.model.StatKind;
import com.oopfp.football.model.StatsLevel;
import com.oopfp.football.repository.CsvAppearanceRepository;
import com.oopfp.football.repository.CsvModelEstimateRepository;
import com.oopfp.football.service.career.Career;
import com.oopfp.football.service.career.CareerAlignment;
import com.oopfp.football.service.career.CareerComparison;
import com.oopfp.football.service.career.CareerPoint;
import com.oopfp.football.service.career.CareerService;
import com.oopfp.football.service.form.FormMetric;
import com.oopfp.football.service.form.FormSeries;
import com.oopfp.football.service.form.FormService;
import com.oopfp.football.support.Fixtures;
import com.oopfp.football.support.InMemoryPlayerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 3.13 UC3 Player Form, UC4 / UC18 careers. */
class MoreServicesTest {

    private final Fixtures fx = new Fixtures();
    private final FormService form = new FormService(new CsvAppearanceRepository("/fixtures/player_matches_small.csv"));
    private final CsvModelEstimateRepository estimates = new CsvModelEstimateRepository("/fixtures/model_estimates_small.csv");

    private static final StatCatalog CAREER_STATS = new StatCatalog(List.of(
            stat("goals", Availability.ALL), stat("assists", Availability.ALL), stat("np_xg", Availability.EVENT)));

    private static StatDefinition stat(String key, Availability a) {
        return new StatDefinition(key, key, StatCategory.SCORING, StatKind.COUNT, true, a, false, "");
    }

    private static PlayerSeason season(Player p, int year, Competition c, double age, int minutes, int goals,
                                       int assists, Double npXg, Long value, String club) {
        Map<String, Double> v = new HashMap<>();
        v.put("goals", (double) goals);
        v.put("assists", (double) assists);
        if (npXg != null) {
            v.put("np_xg", npXg);
        }
        return PlayerSeason.create(p, new SeasonData(club, c, Season.of(year), Role.STRIKER, age, 30, 25, minutes, value,
                npXg == null ? StatsLevel.BASIC : StatsLevel.EVENT_PROVIDER_XG, v));
    }

    @Test
    @DisplayName("FM-01 form, goals, window 2: values 1, 0, 2, 1 (CL), 0 and rolling 1, 0.5, 1, 1.5, 0.5")
    void rolling() {
        FormSeries s = form.form(fx.player(1), Season.of(2015), FormMetric.GOALS, 2);
        assertEquals(List.of(1.0, 0.0, 2.0, 1.0, 0.0), s.points().stream().map(p -> p.value().getAsDouble()).toList());
        assertEquals(List.of(1.0, 0.5, 1.0, 1.5, 0.5),
                s.points().stream().map(p -> p.rollingAverage().getAsDouble()).toList());
        assertEquals(4.0, s.total());
    }

    @Test
    @DisplayName("FM-02 xG form skips the Champions League match (no event data) without breaking the average")
    void eventMetric() {
        FormSeries s = form.form(fx.player(1), Season.of(2015), FormMetric.NP_XG, 5);
        assertTrue(s.points().get(3).value().isEmpty());
        assertTrue(s.points().get(3).rollingAverage().isEmpty());
        assertEquals((0.4 + 0.3 + 1.2 + 0.5) / 4, s.points().get(4).rollingAverage().getAsDouble(), 1e-12);
        assertEquals(2.4, s.total(), 1e-12);
    }

    @Test
    @DisplayName("FM-03 metrics offered: all 7 for an event season, only the 4 basic ones for 2016-17; window 0 refused")
    void availableMetrics() {
        assertEquals(7, form.availableMetrics(fx.player(1), Season.of(2015)).size());
        assertEquals(List.of(FormMetric.GOALS, FormMetric.ASSISTS, FormMetric.GOALS_AND_ASSISTS, FormMetric.MINUTES),
                form.availableMetrics(fx.player(1), Season.of(2016)));
        assertThrows(IllegalArgumentException.class, () -> form.form(fx.player(1), Season.of(2015), FormMetric.GOALS, 0));
    }

    @Test
    @DisplayName("CR-01 career: two league clubs in one season are added up; CL kept apart; estimated npxG flagged")
    void career() {
        Player p = new Player(1, "Career Player", 180);
        season(p, 2015, Competition.LA_LIGA, 27.5, 1500, 10, 2, 8.0, 30_000_000L, "Club A");
        season(p, 2015, Competition.SERIE_A, 27.6, 900, 4, 1, 3.0, 25_000_000L, "Club B");
        season(p, 2015, Competition.CHAMPIONS_LEAGUE, 27.5, 500, 3, 0, null, null, "Club A");
        season(p, 2016, Competition.LA_LIGA, 28.5, 2000, 12, 3, null, 40_000_000L, "Club A");
        Career c = new CareerService(estimates, CAREER_STATS).career(p);
        assertEquals(2, c.league().size());
        CareerPoint y15 = c.league().get(0);
        assertEquals(14, y15.goals());
        assertEquals(2400, y15.minutes());
        assertEquals(List.of("Club A", "Club B"), y15.clubs());
        assertEquals(11.0, y15.npXg().getAsDouble(), 1e-12);
        assertFalse(y15.npXgEstimated());
        assertEquals(30_000_000L, y15.marketValueEur().getAsLong());
        assertEquals(20.5, c.league().get(1).npXg().getAsDouble(), "estimate of player 1, La Liga 2016");
        assertTrue(c.league().get(1).npXgEstimated());
        assertEquals(1, c.championsLeague().size());
        assertEquals((14 + 3) * 90.0 / 2400, y15.goalsAndAssistsPer90(), 1e-12);
    }

    @Test
    @DisplayName("CR-02 compare careers by age: rows on a shared age axis; a side is empty where that player has no season")
    void compareCareers() {
        Player a = new Player(10, "Old", 180);
        Player b = new Player(11, "Young", 180);
        season(a, 2015, Competition.LA_LIGA, 30.2, 2000, 10, 1, null, null, "X");
        season(a, 2016, Competition.LA_LIGA, 31.2, 2000, 8, 1, null, null, "X");
        season(b, 2020, Competition.LA_LIGA, 31.4, 2000, 20, 1, null, null, "Y");
        CareerService cs = new CareerService(estimates, CAREER_STATS);
        CareerComparison byAge = cs.compare(a, b, CareerAlignment.BY_AGE);
        assertEquals(List.of(30, 31), byAge.rows().stream().map(CareerComparison.Row::key).toList());
        assertTrue(byAge.rows().get(0).b().isEmpty());
        assertEquals(8, byAge.rows().get(1).a().orElseThrow().goals());
        assertEquals(20, byAge.rows().get(1).b().orElseThrow().goals());
        CareerComparison bySeason = cs.compare(a, b, CareerAlignment.BY_SEASON);
        assertEquals(3, bySeason.rows().size());
        assertEquals("2020-21", bySeason.rows().get(2).label());
    }
}
