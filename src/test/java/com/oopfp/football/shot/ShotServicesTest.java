package com.oopfp.football.shot;

import com.oopfp.football.filter.Filter;
import com.oopfp.football.filter.ShotFilterBuilder;
import com.oopfp.football.model.Competition;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.StatsLevel;
import com.oopfp.football.model.shot.BodyPart;
import com.oopfp.football.model.shot.DataSource;
import com.oopfp.football.model.shot.Match;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.model.shot.Situation;
import com.oopfp.football.model.shot.Team;
import com.oopfp.football.repository.CsvModelEstimateRepository;
import com.oopfp.football.repository.CsvShotRepository;
import com.oopfp.football.service.shot.FinishingReport;
import com.oopfp.football.service.shot.FinishingService;
import com.oopfp.football.service.shot.FinishingVerdict;
import com.oopfp.football.service.shot.MatchDetailService;
import com.oopfp.football.service.shot.PoissonBinomial;
import com.oopfp.football.service.shot.ShotMap;
import com.oopfp.football.service.shot.ShotMapService;
import com.oopfp.football.service.shot.XgRace;
import com.oopfp.football.service.xg.PipelineXgModel;
import com.oopfp.football.service.xg.ProviderXgModel;
import com.oopfp.football.support.Fixtures;
import com.oopfp.football.support.InMemoryShotRepository;
import com.oopfp.football.support.SeasonBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static com.oopfp.football.support.ShotBuilder.aShot;
import static org.junit.jupiter.api.Assertions.*;

/** TDD 3.11 Shot services: UC7 shot map, UC8 filters, UC5 finishing, UC9 xG race. */
class ShotServicesTest {

    private final Fixtures fx = new Fixtures();
    private final CsvShotRepository shots = new CsvShotRepository("/fixtures/shots_small.csv", "/fixtures/matches_small.csv");
    private final CsvModelEstimateRepository estimates = new CsvModelEstimateRepository("/fixtures/model_estimates_small.csv");

    @Test
    @DisplayName("SS-01 Poisson-binomial of two 50% shots: 0, 1, 2 goals = 0.25, 0.5, 0.25; P(>=1) = 0.75")
    void poissonBinomial() {
        double[] f = PoissonBinomial.distribution(new double[]{0.5, 0.5});
        assertArrayEquals(new double[]{0.25, 0.5, 0.25}, f, 1e-12);
        assertEquals(0.75, PoissonBinomial.atLeast(new double[]{0.5, 0.5}, 1), 1e-12);
        assertEquals(0.75, PoissonBinomial.atMost(new double[]{0.5, 0.5}, 1), 1e-12);
        assertEquals(1.0, PoissonBinomial.distribution(new double[0])[0]);
        assertThrows(IllegalArgumentException.class, () -> PoissonBinomial.distribution(new double[]{1.2}));
    }

    @Test
    @DisplayName("SS-02 shot map of Suárez 2015-16 (fixture): 3 shots, 2 goals, xG 0.38 + 0.76 + 0.12 under Model v2")
    void shotMap() {
        ShotMap m = new ShotMapService(shots).shotMap(fx.suarez2015(), new PipelineXgModel(), Filter.all());
        assertEquals(3, m.summary().shots());
        assertEquals(2, m.summary().goals());
        assertEquals(1.26, m.summary().xg(), 1e-9);
        assertEquals("all", m.filterText());
    }

    @Test
    @DisplayName("SS-03 UC8: a header filter leaves 1 shot; the filter text is shown")
    void filteredMap() {
        ShotMap m = new ShotMapService(shots).shotMap(fx.suarez2015(), new PipelineXgModel(),
                new ShotFilterBuilder().bodyParts(BodyPart.HEAD).build());
        assertEquals(1, m.points().size());
        assertTrue(m.filterText().contains("HEAD"));
    }

    @Test
    @DisplayName("SS-04 shot map of a basic season is refused; provider xG leaves Wyscout shots unvalued")
    void basicAndUnvalued() {
        assertThrows(IllegalArgumentException.class,
                () -> new ShotMapService(shots).shotMap(fx.suarez2016(), new PipelineXgModel(), Filter.all()));
        PlayerSeason wy17 = SeasonBuilder.aSeason().player(fx.player(1)).season(2017).level(StatsLevel.EVENT_MODEL_XG).build();
        ShotMap m = new ShotMapService(shots).shotMap(wy17, new ProviderXgModel(), Filter.all());
        assertEquals(1, m.summary().shots());
        assertEquals(1, m.summary().unvalued());
        assertEquals(0.0, m.summary().xg());
    }

    @Test
    @DisplayName("SS-05 finishing: penalties left out; skill estimate 1.08 [1.01, 1.15] attached; too few shots for a verdict")
    void finishing() {
        FinishingReport r = new FinishingService(shots, estimates).analyse(fx.suarez2015(), new PipelineXgModel());
        assertEquals(2, r.nonPenalty().shots());
        assertEquals(1, r.nonPenalty().goals());
        assertEquals(0.50, r.nonPenalty().xg(), 1e-9);
        assertEquals(FinishingVerdict.TOO_FEW_SHOTS, r.verdict());
        assertEquals(1.08, r.finishingSkill().getAsDouble());
        assertEquals(1.01, r.finishingLo80().getAsDouble());
        assertEquals(2, r.byBodyPart().size());
        assertEquals(1 - (1 - 0.38) * (1 - 0.12), r.pAtLeastGoals(), 1e-9);
    }

    @Test
    @DisplayName("SS-06 verdict: 10 shots of xG 0.1 and 6 goals is ABOVE; 0 goals from 20 x 0.3 is BELOW; 1 of 10 x 0.1 is AS_EXPECTED")
    void verdicts() {
        assertEquals(FinishingVerdict.ABOVE, verdictFor(10, 0.1, 6));
        assertEquals(FinishingVerdict.BELOW, verdictFor(20, 0.3, 0));
        assertEquals(FinishingVerdict.AS_EXPECTED, verdictFor(10, 0.1, 1));
    }

    private FinishingVerdict verdictFor(int n, double xg, int goals) {
        List<Shot> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            list.add(i < goals ? aShot().player(1).xg(xg).goal().build() : aShot().player(1).xg(xg).build());
        }
        PlayerSeason ps = SeasonBuilder.aSeason().player(1, "P").build();
        return new FinishingService(new InMemoryShotRepository(list, List.of()), estimates)
                .analyse(ps, new PipelineXgModel()).verdict();
    }

    @Test
    @DisplayName("SS-07 xG race of match 100: home 0.09, away 0.38 + 0.76 + 0.12 + 0.03; goals 0-2; W + D + L = 1")
    void race() {
        XgRace r = new MatchDetailService(shots).race(100, new PipelineXgModel(), Filter.all());
        assertEquals(5, r.steps().size());
        assertEquals(0.09, r.homeXg(), 1e-9);
        assertEquals(1.29, r.awayXg(), 1e-9);
        assertEquals(0, r.homeGoals());
        assertEquals(2, r.awayGoals());
        assertEquals(1.29, r.steps().get(4).awayXg(), 1e-9);
        assertEquals(1.0, r.homeWinProbability() + r.drawProbability() + r.awayWinProbability(), 1e-9);
        assertTrue(r.awayWinProbability() > r.homeWinProbability());
    }

    @Test
    @DisplayName("SS-08 xG race with a non-penalty filter drops the penalty; an unknown match id is refused")
    void raceFilterAndUnknown() {
        XgRace r = new MatchDetailService(shots).race(100, new PipelineXgModel(),
                new ShotFilterBuilder().nonPenaltyOnly().build());
        assertEquals(4, r.steps().size());
        assertEquals(0.53, r.awayXg(), 1e-9);
        assertThrows(IllegalArgumentException.class,
                () -> new MatchDetailService(shots).race(999, new PipelineXgModel(), Filter.all()));
    }

    @Test
    @DisplayName("SS-09 home side found by Team equality (any instance); draw = P(0-0) + P(1-1) = 0.6 x 0.9 + 0.4 x 0.1")
    void homeDetection() {
        Match m = new Match(7, DataSource.STATSBOMB, Competition.LA_LIGA, Season.of(2015), LocalDate.of(2015, 9, 1),
                new Team("Home FC"), new Team("Away FC"), 1, 0);
        Shot h = aShot().match(7).team("Home FC", "Away FC", true).xg(0.4).goal().build();
        Shot a = aShot().match(7).team("Away FC", "Home FC", false).xg(0.1).situation(Situation.FREE_KICK).build();
        XgRace r = new MatchDetailService(new InMemoryShotRepository(List.of(h, a), List.of(m)))
                .race(7, new PipelineXgModel(), Filter.all());
        assertEquals(0.4, r.homeXg(), 1e-12);
        assertEquals(0.1, r.awayXg(), 1e-12);
        assertEquals(0.6 * 0.9 + 0.4 * 0.1, r.drawProbability(), 1e-12);
    }
}
