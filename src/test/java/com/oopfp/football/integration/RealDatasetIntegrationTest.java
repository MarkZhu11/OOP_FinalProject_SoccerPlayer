package com.oopfp.football.integration;

import com.oopfp.football.app.AppContext;
import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Role;
import com.oopfp.football.model.StatsLevel;
import com.oopfp.football.repository.CsvRow;
import com.oopfp.football.service.ComparisonResult;
import com.oopfp.football.service.ComparisonRow;
import com.oopfp.football.service.scale.ScaleStrategy;
import com.oopfp.football.service.similarity.SimilarPlayer;
import com.oopfp.football.service.similarity.SimilarityModel;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 5: integration tests on the shipped dataset (values verified in the data on 2026-12-01). */
@Tag("integration")
class RealDatasetIntegrationTest {

    private static AppContext ctx;
    private static long loadMillis;

    @BeforeAll
    static void load() {
        long t0 = System.nanoTime();
        ctx = AppContext.bundled();
        loadMillis = (System.nanoTime() - t0) / 1_000_000;
        System.out.println("AppContext.bundled(): " + loadMillis + " ms, bad rows: " + ctx.badRowCount());
    }

    private static ScaleStrategy scale(String name) {
        return ctx.analytics().scales().stream().filter(s -> s.name().equals(name)).findFirst().orElseThrow();
    }

    private static PlayerSeason season(int id, Competition comp, int year) {
        return ctx.players().findById(id).orElseThrow().getSeasons().stream()
                .filter(ps -> ps.getCompetition() == comp && ps.getSeason().startYear() == year)
                .findFirst().orElseThrow();
    }

    private static PlayerSeason season(String name, Competition comp, int year) {
        Player p = ctx.analytics().search(name).stream().filter(x -> x.getName().equals(name))
                .findFirst().orElseThrow();
        return season(p.getId(), comp, year);
    }

    private static double value(String scaleName, PlayerSeason ps, String key) {
        return scale(scaleName).apply(ps, ctx.analytics().catalog().get(key)).getAsDouble();
    }

    @Test
    @DisplayName("IT-01 AppContext.bundled(): under 5 s; 36,933 player-seasons, 9,783 players")
    void loadsEverything() {
        assertEquals(36_933, ctx.players().findAllSeasons().size());
        assertEquals(9_783, ctx.players().findAll().size());
        assertEquals(0, ctx.badRowCount());
        assertEquals(52, ctx.analytics().catalog().all().size());
        assertEquals(8, ctx.analytics().catalog().radarAxes().size());
        assertTrue(loadMillis < 5_000, "load took " + loadMillis + " ms");
    }

    @Test
    @DisplayName("IT-02 search \"suarez\": contains Luis Suárez (id 44352) and Denis Suárez")
    void searchSuarez() {
        List<Player> found = ctx.analytics().search("suarez");
        assertTrue(found.stream().anyMatch(p -> p.getId() == 44352 && p.getName().equals("Luis Suárez")));
        assertTrue(found.stream().anyMatch(p -> p.getName().equals("Denis Suárez")));
    }

    @Test
    @DisplayName("IT-03 Luis Suárez La Liga 2015-16 Total: goals 40, assists 18, minutes 3150, Striker, StatsBomb")
    void suarezTotals() {
        PlayerSeason ps = season(44352, Competition.LA_LIGA, 2015);
        assertEquals(40, value("Total", ps, "goals"));
        assertEquals(18, value("Total", ps, "assists"));
        assertEquals(3150, ps.getMinutes());
        assertEquals(Role.STRIKER, ps.getRole());
        assertEquals(StatsLevel.EVENT_PROVIDER_XG, ps.getStatsLevel());
    }

    @Test
    @DisplayName("IT-04 same season Per 90: goals = 40 / 3150 x 90 = 1.143")
    void suarezPer90() {
        assertEquals(1.143, value("Per 90", season(44352, Competition.LA_LIGA, 2015), "goals"), 0.0005);
    }

    @Test
    @DisplayName("IT-05 Lionel Messi La Liga 2017-18: goals 34, assists 14, Wyscout (my xG), np_xg present")
    void messi() {
        PlayerSeason ps = season("Lionel Messi", Competition.LA_LIGA, 2017);
        assertEquals(34, value("Total", ps, "goals"));
        assertEquals(14, value("Total", ps, "assists"));
        assertEquals(StatsLevel.EVENT_MODEL_XG, ps.getStatsLevel());
        assertTrue(ps.value(ctx.analytics().catalog().get("np_xg")).isPresent());
    }

    @Test
    @DisplayName("IT-05b Luis Suárez La Liga 2015-16: finishing (37 - 23.731) / 23.731 = +0.56, on the radar")
    void suarezFinishing() {
        PlayerSeason ps = season(44352, Competition.LA_LIGA, 2015);
        assertEquals(0.5591, value("Total", ps, "finishing_vs_xg"), 0.0005);
        assertTrue(ctx.analytics().catalog().get("finishing_vs_xg").isRadarAxis());
    }

    @Test
    @DisplayName("IT-06 Mesut Özil Champions League 2015-16: basic, xa empty, percentile empty, not qualified (720 min)")
    void ozil() {
        PlayerSeason ps = season("Mesut Özil", Competition.CHAMPIONS_LEAGUE, 2015);
        assertFalse(ps.hasEventData());
        assertTrue(ps.value(ctx.analytics().catalog().get("xa")).isEmpty());
        assertTrue(scale("Percentile").apply(ps, ctx.analytics().catalog().get("goals")).isEmpty());
        assertFalse(ps.isQualified());
        assertEquals(720, ps.getMinutes());
    }

    @Test
    @DisplayName("IT-07 compare Suárez 2015-16, Kane 2015-16, Messi 2017-18 in Total: goals 40, 25, 34; best Suárez")
    void compare() {
        List<PlayerSeason> three = List.of(season(44352, Competition.LA_LIGA, 2015),
                season("Harry Kane", Competition.PREMIER_LEAGUE, 2015),
                season("Lionel Messi", Competition.LA_LIGA, 2017));
        ComparisonResult r = ctx.analytics().compare(three, scale("Total"));
        ComparisonRow goals = r.rows().stream().filter(x -> x.stat().getKey().equals("goals")).findFirst().orElseThrow();
        assertEquals(List.of(40.0, 25.0, 34.0), goals.values().stream().map(v -> v.getAsDouble()).toList());
        assertEquals(0, goals.bestIndex());
    }

    @Test
    @DisplayName("IT-08 similar players for Suárez 2015-16, both models: 5 each, 2015-16 event data, sorted, not Suárez")
    void similar() {
        PlayerSeason target = season(44352, Competition.LA_LIGA, 2015);
        for (SimilarityModel model : ctx.analytics().similarityModels()) {
            List<SimilarPlayer> list = ctx.analytics().similar(target, model, 5);
            assertEquals(5, list.size(), model.name());
            for (int i = 0; i < list.size(); i++) {
                PlayerSeason ps = list.get(i).season();
                assertEquals(2015, ps.getSeason().startYear());
                assertTrue(ps.hasEventData());
                assertNotEquals(44352, ps.getPlayer().getId());
                if (i > 0) {
                    assertTrue(list.get(i - 1).similarity() >= list.get(i).similarity());
                }
            }
            System.out.println(model.name() + ": " + list.stream()
                    .map(s -> s.season().label() + String.format(" %.3f", s.similarity())).toList());
        }
    }

    @Test
    @DisplayName("IT-09 PlayerSeason.isQualified() agrees with the qualified column on every row")
    void qualifiedMatchesDataset() throws IOException {
        Map<String, Boolean> expected = new HashMap<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                getClass().getResourceAsStream(AppContext.PLAYER_SEASONS), StandardCharsets.UTF_8))) {
            List<String> header = CsvRow.splitLine(in.readLine());
            Map<String, Integer> cols = new HashMap<>();
            for (int i = 0; i < header.size(); i++) cols.put(header.get(i), i);
            String line;
            while ((line = in.readLine()) != null) {
                CsvRow row = new CsvRow(cols, CsvRow.splitLine(line));
                expected.put(row.getString("tm_player_id") + "|" + row.getString("competition") + "|"
                        + row.getString("season_start"), row.getBoolean("qualified"));
            }
        }
        for (PlayerSeason ps : ctx.players().findAllSeasons()) {
            String key = ps.getPlayer().getId() + "|" + ps.getCompetition().label() + "|" + ps.getSeason().startYear();
            assertEquals(expected.get(key), ps.isQualified(), key);
        }
    }
}
