package com.oopfp.football.app;

import com.oopfp.football.filter.Filter;
import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Season;
import com.oopfp.football.repository.LazyShotRepository;
import com.oopfp.football.service.shot.ShotMap;
import com.oopfp.football.support.FixtureRepositoryFactory;
import com.oopfp.football.support.InMemoryShortlistStore;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Abstract Factory + Dependency Inversion: the whole program wired from a test family of repositories. */
class AppContextFixtureTest {

    @Test
    @DisplayName("AC-01 AppContext built from the fixture factory: search, lazy shots and the facade work on fixture rows")
    void wholeProgramRunsOnFixtures() {
        AppContext ctx = AppContext.create(new FixtureRepositoryFactory(), new InMemoryShortlistStore());

        Player suarez = ctx.analytics().search("luis suarez").get(0);
        assertEquals("Luis Suárez", suarez.getName());
        PlayerSeason s2015 = suarez.getSeasons().stream()
                .filter(ps -> ps.getSeason().equals(Season.of(2015)) && ps.getCompetition() == Competition.LA_LIGA)
                .findFirst().orElseThrow();

        LazyShotRepository shots = (LazyShotRepository) ctx.shots();
        assertFalse(shots.isLoaded(), "shots must not be read at start-up");
        ShotMap map = ctx.analytics().shotMap(s2015, ctx.analytics().xgModels().get(0), Filter.all());
        assertTrue(shots.isLoaded());
        assertEquals(3, map.summary().shots());
        assertEquals(0, ctx.badRowCount());
    }
}
