package com.oopfp.football.ui;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** UC4 radar: radial axis strategies (no JavaFX needed). */
class RadarScaleTest {

    @Test
    @DisplayName("RS-01 top zoom: 0 -> 0, 45 -> 0.2, 90 -> 0.4, 95 -> 0.7, 100 -> 1; out of range clamped")
    void topZoom() {
        RadarScale s = RadarScale.topZoom();
        assertEquals(0, s.fraction(0), 1e-9);
        assertEquals(0.2, s.fraction(45), 1e-9);
        assertEquals(0.4, s.fraction(90), 1e-9);
        assertEquals(0.7, s.fraction(95), 1e-9);
        assertEquals(1, s.fraction(100), 1e-9);
        assertEquals(1, s.fraction(130), 1e-9);
        assertEquals(0, s.fraction(-5), 1e-9);
        assertEquals(List.of(50.0, 90.0, 95.0, 100.0), s.rings());
    }

    @Test
    @DisplayName("RS-02 top zoom spreads 92 vs 97 six times wider than linear; order is kept everywhere")
    void zoomKeepsOrder() {
        RadarScale zoom = RadarScale.topZoom(), lin = RadarScale.linear();
        assertEquals(6 * (lin.fraction(97) - lin.fraction(92)), zoom.fraction(97) - zoom.fraction(92), 1e-9);
        double prev = -1;
        for (int p = 0; p <= 100; p++) {
            assertTrue(zoom.fraction(p) > prev);
            prev = zoom.fraction(p);
        }
    }

    @Test
    @DisplayName("RS-03 knots must run from (0,0) to (100,1) and go up")
    void badKnots() {
        assertThrows(IllegalArgumentException.class, () -> new PiecewiseRadarScale("x", "x",
                new double[]{0, 90}, new double[]{0, 1}, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new PiecewiseRadarScale("x", "x",
                new double[]{0, 90, 80, 100}, new double[]{0, 0.4, 0.5, 1}, List.of()));
    }
}
