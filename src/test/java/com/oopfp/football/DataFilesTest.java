package com.oopfp.football;

import com.oopfp.football.repository.DerivedStats;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Checks that the bundled dataset is on the classpath and has the expected shape (see docs/data_dictionary.md). */
@org.junit.jupiter.api.Tag("integration")
class DataFilesTest {

    private List<String> lines(String file) throws IOException {
        InputStream in = getClass().getResourceAsStream("/data/" + file);
        assertNotNull(in, "missing resource /data/" + file);
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return r.lines().toList();
        }
    }

    @Test
    void playerSeasonFileHasOneRowPerPlayerSeason() throws IOException {
        List<String> rows = lines("player_seasons_all.csv");
        assertEquals(36933, rows.size() - 1); // minus the header
        assertTrue(rows.get(0).startsWith("tm_player_id,player,club,competition,season_start"));
    }

    @Test
    void everyRowHasAsManyCellsAsTheHeader() throws IOException {
        for (String file : List.of("player_seasons_all.csv", "stat_definitions.csv")) {
            List<String> rows = lines(file);
            int cells = rows.get(0).split(",", -1).length;
            for (String row : rows) {
                assertEquals(cells, row.split(",", -1).length, file + ": " + row);
            }
        }
    }

    @Test
    void everyStatisticColumnHasADefinition() throws IOException {
        // derived statistics are computed while loading, so the player file has no column for them
        List<String> keys = lines("stat_definitions.csv").stream().skip(1).map(l -> l.split(",", -1)[0])
                .filter(k -> !DerivedStats.KEYS.contains(k)).toList();
        assertEquals(51, keys.size());
        String[] header = lines("player_seasons_all.csv").get(0).split(",", -1);
        assertEquals(keys, List.of(header).subList(header.length - 51, header.length));
    }
}
