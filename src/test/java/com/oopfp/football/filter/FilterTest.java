package com.oopfp.football.filter;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Role;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.StatsLevel;
import com.oopfp.football.model.shot.BodyPart;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.model.shot.ShotOutcome;
import com.oopfp.football.model.shot.Situation;
import com.oopfp.football.service.xg.PipelineXgModel;
import com.oopfp.football.support.SeasonBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.oopfp.football.support.ShotBuilder.aShot;
import static org.junit.jupiter.api.Assertions.*;

/** TDD 3.10 Filters (Composite / Specification + Builder), UC13 and UC8. */
class FilterTest {

    private final PlayerSeason striker = SeasonBuilder.aSeason().player(1, "Kylian Mbappé").role(Role.STRIKER)
            .competition(Competition.LIGUE_1).season(2017).minutes(2500).build();
    private final PlayerSeason winger = SeasonBuilder.aSeason().player(2, "Winger").role(Role.WINGER)
            .competition(Competition.LA_LIGA).season(2015).minutes(800).build();
    private final PlayerSeason clRow = SeasonBuilder.aSeason().player(3, "CL").role(Role.STRIKER)
            .competition(Competition.CHAMPIONS_LEAGUE).season(2015).minutes(1000).level(StatsLevel.BASIC).build();

    @Test
    @DisplayName("FL-01 an empty composite accepts everything; AND, OR and NOT combine filters")
    void composite() {
        Filter<Integer> all = Filter.all();
        Filter<Integer> even = Filter.of("even", i -> i % 2 == 0);
        Filter<Integer> big = Filter.of("big", i -> i > 10);
        assertTrue(all.test(7));
        assertTrue(even.and(big).test(12));
        assertFalse(even.and(big).test(8));
        assertTrue(even.or(big).test(11));
        assertFalse(even.or(big).test(3));
        assertTrue(even.negate().test(3));
        assertEquals("(even OR big)", even.or(big).describe());
        assertEquals("NOT even", even.negate().describe());
        assertFalse(new AnyOf<Integer>(List.of()).test(1));
    }

    @Test
    @DisplayName("FL-02 PlayerFilterBuilder: role, competition, season and minimum minutes all apply together")
    void playerFilter() {
        Filter<PlayerSeason> f = new PlayerFilterBuilder().roles(Role.STRIKER, Role.WINGER)
                .competitions(Competition.LIGUE_1, Competition.LA_LIGA).season(Season.of(2017)).minMinutes(900).build();
        assertTrue(f.test(striker));
        assertFalse(f.test(winger));
        assertTrue(f.describe().contains("minutes >= 900"));
        assertTrue(new PlayerFilterBuilder().build().test(winger), "no rule = everything");
    }

    @Test
    @DisplayName("FL-03 club (accents ignored), age range, qualified, event data, leagues only")
    void moreRules() {
        assertTrue(new PlayerFilterBuilder().club("test fc").build().test(striker));
        assertTrue(new PlayerFilterBuilder().ageBetween(24, 26).build().test(striker));
        assertFalse(new PlayerFilterBuilder().ageBetween(30, 35).build().test(striker));
        assertTrue(new PlayerFilterBuilder().qualifiedOnly().build().test(striker));
        assertFalse(new PlayerFilterBuilder().qualifiedOnly().build().test(winger));
        assertFalse(new PlayerFilterBuilder().eventDataOnly().build().test(clRow));
        assertFalse(new PlayerFilterBuilder().leaguesOnly().build().test(clRow));
    }

    @Test
    @DisplayName("FL-04 builder validation: negative minutes and min age > max age are rejected")
    void validation() {
        assertThrows(IllegalArgumentException.class, () -> new PlayerFilterBuilder().minMinutes(-1).build());
        assertThrows(IllegalArgumentException.class, () -> new PlayerFilterBuilder().ageBetween(30, 20).build());
    }

    @Test
    @DisplayName("FL-05 ShotFilterBuilder: body part, situation, outcome, non-penalty and xG range")
    void shotFilter() {
        Shot header = aShot().header().situation(Situation.CORNER).goal().xg(0.3).build();
        Shot pen = aShot().situation(Situation.PENALTY).goal().build();
        Shot longShot = aShot().outcome(ShotOutcome.OFF_TARGET).xg(0.02).build();
        assertTrue(new ShotFilterBuilder().bodyParts(BodyPart.HEAD).build().test(header));
        assertFalse(new ShotFilterBuilder().bodyParts(BodyPart.HEAD).build().test(longShot));
        assertTrue(new ShotFilterBuilder().situations(Situation.CORNER, Situation.SET_PIECE).build().test(header));
        assertTrue(new ShotFilterBuilder().outcomes(ShotOutcome.GOAL).build().test(pen));
        assertFalse(new ShotFilterBuilder().nonPenaltyOnly().build().test(pen));
        Filter<Shot> bigChances = new ShotFilterBuilder().xgBetween(new PipelineXgModel(), 0.25, 1.0).build();
        assertTrue(bigChances.test(header));
        assertFalse(bigChances.test(longShot));
        assertTrue(bigChances.test(pen), "penalty xG 0.76");
    }

    @Test
    @DisplayName("FL-06 xG range must satisfy 0 <= min <= max <= 1")
    void shotValidation() {
        PipelineXgModel m = new PipelineXgModel();
        assertThrows(IllegalArgumentException.class, () -> new ShotFilterBuilder().xgBetween(m, 0.5, 0.2).build());
        assertThrows(IllegalArgumentException.class, () -> new ShotFilterBuilder().xgBetween(m, -0.1, 0.2).build());
        assertThrows(IllegalArgumentException.class, () -> new ShotFilterBuilder().xgBetween(m, 0.1, 1.2).build());
    }
}
