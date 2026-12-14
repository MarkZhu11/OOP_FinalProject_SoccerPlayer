package com.oopfp.football.repository;

import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.model.StatOrigin;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DerivedStatsTest {

    private final StatCatalog catalog = new StatCatalog(new StatDefinitionCsvLoader().load("/data/stat_definitions.csv"));

    @Test
    @DisplayName("DS-01 12 np goals from 8.0 npxG: finishing = +0.5, origin of npxG kept")
    void finishingRatio() {
        Map<String, Double> values = new HashMap<>(Map.of("np_goals", 12.0, "np_xg", 8.0));
        Map<String, StatOrigin> origins = new HashMap<>(Map.of("np_xg", StatOrigin.OPTA));
        DerivedStats.addTo(catalog, values, origins);
        assertEquals(0.5, values.get(DerivedStats.FINISHING), 1e-9);
        assertEquals(StatOrigin.OPTA, origins.get(DerivedStats.FINISHING));
    }

    @Test
    @DisplayName("DS-02 npxG under 3.0 or no npxG: no finishing value (never 0)")
    void tooFewChances() {
        Map<String, Double> values = new HashMap<>(Map.of("np_goals", 3.0, "np_xg", 0.44));
        DerivedStats.addTo(catalog, values, new HashMap<>());
        assertFalse(values.containsKey(DerivedStats.FINISHING));
        Map<String, Double> noXg = new HashMap<>(Map.of("np_goals", 10.0));
        DerivedStats.addTo(catalog, noXg, new HashMap<>());
        assertFalse(noXg.containsKey(DerivedStats.FINISHING));
    }

    @Test
    @DisplayName("DS-03 no np_goals: goals 16 - 6 penalties = 10 from 10.367 npxG, finishing = -0.035")
    void goalsMinusPenalties() {
        Map<String, Double> values = new HashMap<>(Map.of("goals", 16.0, "pens_scored", 6.0, "np_xg", 10.367));
        DerivedStats.addTo(catalog, values, new HashMap<>());
        assertEquals((10 - 10.367) / 10.367, values.get(DerivedStats.FINISHING), 1e-9);
    }
}
