package com.oopfp.football.repository;

import com.oopfp.football.model.Appearance;
import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.shot.DataSource;
import com.oopfp.football.model.shot.Match;
import com.oopfp.football.model.shot.PenaltyShot;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.service.xg.LogisticCoefficients;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 3.8 Loading the shot, match, appearance and model files; the lazy proxies. */
class ExtraLoadingTest {

    static final String SHOTS = "/fixtures/shots_small.csv";
    static final String MATCHES = "/fixtures/matches_small.csv";
    static final String APPEARANCES = "/fixtures/player_matches_small.csv";

    private final CsvShotRepository shots = new CsvShotRepository(SHOTS, MATCHES);

    @Test
    @DisplayName("LD-10 shots fixture: 7 valid shots, 2 bad rows skipped (angle 200, empty xg_v2), penalty becomes PenaltyShot")
    void shotsLoad() {
        assertEquals(2, shots.badRowCount());
        assertEquals(5, shots.findByMatch(100).size());
        assertEquals(2, shots.findByMatch(200).size());
        List<Shot> suarez15 = shots.findByPlayerSeason(1, Competition.LA_LIGA, Season.of(2015));
        assertEquals(3, suarez15.size());
        assertEquals(1, suarez15.stream().filter(s -> s instanceof PenaltyShot).count());
    }

    @Test
    @DisplayName("LD-11 shots are in time order; an unlinked shooter is in his match but in no player's list")
    void order() {
        List<Shot> m = shots.findByMatch(100);
        assertEquals(List.of(1L, 2L, 3L, 4L, 5L), m.stream().map(Shot::getId).toList());
        Shot aduriz = m.get(0);
        assertTrue(aduriz.getPlayerId().isEmpty());
        assertTrue(shots.findByPlayerSeason(6, Competition.LA_LIGA, Season.of(2017)).isEmpty());
    }

    @Test
    @DisplayName("LD-12 matches: StatsBomb score 0-2; Wyscout score empty; Wyscout shot has no provider xG")
    void matches() {
        Match sb = shots.findMatch(100).orElseThrow();
        assertEquals(0, sb.homeScore().getAsInt());
        assertEquals(2, sb.awayScore().getAsInt());
        Match wy = shots.findMatch(200).orElseThrow();
        assertEquals(DataSource.WYSCOUT, wy.source());
        assertTrue(wy.homeScore().isEmpty());
        assertTrue(shots.findByMatch(200).get(0).getProviderXg().isEmpty());
        assertEquals(2, shots.findAllMatches().size());
    }

    @Test
    @DisplayName("PT-03 Flyweight: all shots and matches share 3 Team objects (same instance in shot and match)")
    void sharedTeams() {
        assertEquals(3, shots.teamCount());
        Shot s = shots.findByMatch(100).get(0);
        assertSame(shots.findMatch(100).orElseThrow().home(), s.getTeam());
    }

    @Test
    @DisplayName("PT-04 Proxy: LazyShotRepository loads nothing until the first call, then loads exactly once")
    void lazyShots() {
        AtomicInteger loads = new AtomicInteger();
        LazyShotRepository lazy = new LazyShotRepository(() -> {
            loads.incrementAndGet();
            return new CsvShotRepository(SHOTS, MATCHES);
        });
        assertFalse(lazy.isLoaded());
        assertEquals(0, loads.get());
        assertEquals(5, lazy.findByMatch(100).size());
        assertEquals(2, lazy.findAllMatches().size());
        assertTrue(lazy.isLoaded());
        assertEquals(1, loads.get());
    }

    @Test
    @DisplayName("LD-13 appearances: sorted by date per player; event columns empty for CL and basic seasons")
    void appearances() {
        CsvAppearanceRepository repo = new CsvAppearanceRepository(APPEARANCES);
        assertEquals(8, repo.size());
        List<Appearance> all = repo.findByPlayer(1);
        assertEquals(7, all.size());
        assertEquals(11, all.get(0).gameId());
        List<Appearance> s15 = repo.findByPlayerSeason(1, Season.of(2015));
        assertEquals(5, s15.size());
        Appearance cl = s15.stream().filter(a -> a.competition() == Competition.CHAMPIONS_LEAGUE).findFirst().orElseThrow();
        assertFalse(cl.hasEventData());
        assertTrue(repo.findByPlayer(999).isEmpty());
    }

    @Test
    @DisplayName("PT-05 Proxy: LazyAppearanceRepository loads on first use only")
    void lazyAppearances() {
        AtomicInteger loads = new AtomicInteger();
        LazyAppearanceRepository lazy = new LazyAppearanceRepository(() -> {
            loads.incrementAndGet();
            return new CsvAppearanceRepository(APPEARANCES);
        });
        assertFalse(lazy.isLoaded());
        lazy.findByPlayer(1);
        lazy.findByPlayer(6);
        assertEquals(1, loads.get());
    }

    @Test
    @DisplayName("LD-14 a .gz file is read as a gzip-compressed CSV")
    void gzip(@TempDir Path dir) throws IOException {
        Path gz = dir.resolve("player_matches.csv.gz");
        try (InputStream in = getClass().getResourceAsStream(APPEARANCES);
             OutputStream out = new GZIPOutputStream(Files.newOutputStream(gz))) {
            in.transferTo(out);
        }
        assertEquals(8, new CsvAppearanceRepository(gz.toString()).size());
    }

    @Test
    @DisplayName("LD-15 model estimates: finishing skill for an event season, estimated npxG for a basic one")
    void estimates() {
        CsvModelEstimateRepository repo = new CsvModelEstimateRepository("/fixtures/model_estimates_small.csv");
        assertEquals(1.08, repo.find(1, Competition.LA_LIGA, Season.of(2015)).orElseThrow().finishing().getAsDouble());
        assertEquals(20.5, repo.find(1, Competition.LA_LIGA, Season.of(2016)).orElseThrow().estimatedNpXg().getAsDouble());
        assertTrue(repo.find(1, Competition.LA_LIGA, Season.of(2016)).orElseThrow().finishing().isEmpty());
        assertTrue(repo.find(2, Competition.LA_LIGA, Season.of(2015)).isEmpty());
    }

    @Test
    @DisplayName("LD-16 xG coefficients: both sources load; a source without its intercept is rejected")
    void coefficients() {
        LogisticCoefficients c = new XgCoefficientCsvLoader().loadCoefficients("/fixtures/xg_logistic_coefficients.csv");
        assertNotNull(c.forSource(DataSource.STATSBOMB));
        assertNotNull(c.forSource(DataSource.WYSCOUT));
        LogisticCoefficients.Builder b = new LogisticCoefficients.Builder().add(DataSource.WYSCOUT, "angle", 0.01);
        assertThrows(IllegalArgumentException.class, b::build);
        assertThrows(IllegalArgumentException.class,
                () -> new LogisticCoefficients.Builder().add(DataSource.WYSCOUT, "x", Double.NaN));
    }

    @Test
    @DisplayName("LD-17 a missing shots file raises DataLoadException only when the lazy proxy is first used")
    void missingFile() {
        ShotRepository lazy = new CsvRepositoryFactory("/no-such-folder").shots();
        assertThrows(DataLoadException.class, () -> lazy.findByMatch(1));
    }
}
