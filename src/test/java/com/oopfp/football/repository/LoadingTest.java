package com.oopfp.football.repository;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.model.StatKind;
import com.oopfp.football.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 3.1 Loading (repository). */
class LoadingTest {

    private final Fixtures fx = new Fixtures();

    @Test
    @DisplayName("LD-01 load players_small.csv: 7 player-seasons, 0 bad rows")
    void loadsFixturePlayers() {
        PlayerSeasonCsvLoader loader = new PlayerSeasonCsvLoader(fx.catalog);
        List<PlayerSeason> seasons = loader.load(Fixtures.PLAYERS);
        assertEquals(7, seasons.size());
        assertEquals(0, loader.badRowCount());
    }

    @Test
    @DisplayName("LD-02 loadFrom(players_small.csv): 6 players; player 1 has 2 seasons")
    void repositoryIndexesPlayers() {
        CsvPlayerRepository repo = new CsvPlayerRepository(new PlayerSeasonCsvLoader(fx.catalog));
        assertEquals(6, repo.loadFrom(Fixtures.PLAYERS));
        assertEquals(2, repo.findById(1).orElseThrow().getSeasons().size());
    }

    @Test
    @DisplayName("LD-03 load bad_rows.csv: 2 objects, badRowCount() == 2, no exception")
    void badRowsAreSkippedAndCounted() {
        PlayerSeasonCsvLoader loader = new PlayerSeasonCsvLoader(fx.catalog);
        List<PlayerSeason> seasons = loader.load("/fixtures/bad_rows.csv");
        assertEquals(2, seasons.size());
        assertEquals(2, loader.badRowCount());
    }

    @Test
    @DisplayName("LD-04 load a path that does not exist: DataLoadException naming the file")
    void missingFile() {
        DataLoadException e = assertThrows(DataLoadException.class,
                () -> new StatDefinitionCsvLoader().load("/fixtures/does_not_exist.csv"));
        assertTrue(e.getMessage().contains("does_not_exist.csv"));
    }

    @Test
    @DisplayName("LD-05 load no_header.csv: DataLoadException")
    void emptyFile() {
        assertThrows(DataLoadException.class, () -> new StatDefinitionCsvLoader().load("/fixtures/no_header.csv"));
    }

    @Test
    @DisplayName("LD-06 getDouble on an empty cell: OptionalDouble.empty()")
    void emptyCellIsEmpty() {
        CsvRow row = new CsvRow(Map.of("a", 0, "b", 1), List.of("", "2.5"));
        assertTrue(row.getDouble("a").isEmpty());
        assertEquals(2.5, row.getDouble("b").getAsDouble());
    }

    @Test
    @DisplayName("LD-07 quoted cell \"Goals, incl. penalties\": one cell with the comma kept")
    void quotedCellKeepsComma() {
        List<String> cells = CsvRow.splitLine("goals,\"Goals, incl. penalties\",true");
        assertEquals(List.of("goals", "Goals, incl. penalties", "true"), cells);
    }

    @Test
    @DisplayName("LD-08 load stats_small.csv: 6 definitions; aerials_lost lower-is-better; pass_completion_pct RATIO")
    void loadsStatDefinitions() {
        List<StatDefinition> defs = new StatDefinitionCsvLoader().load(Fixtures.STATS);
        assertEquals(6, defs.size());
        assertFalse(fx.stat("aerials_lost").isHigherIsBetter());
        assertEquals(StatKind.RATIO, fx.stat("pass_completion_pct").getKind());
        assertEquals("Goals scored, penalties included", fx.stat("goals").getDescription());
    }
}
