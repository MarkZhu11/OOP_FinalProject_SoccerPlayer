package com.oopfp.football.ui;

import java.util.List;

/**
 * Where a percentile (0-100) is drawn between the centre (0) and the rim (1) of the radar. Compared players
 * are usually all in the top 10%, so the default scale zooms in on 90-100. Each scale names its own rings.
 */
public interface RadarScale {

    String name();

    /** One line under the chart that says how the radius is read. */
    String description();

    /** Position of a percentile on the radius, 0 (centre) to 1 (rim); values outside 0-100 are clamped. */
    double fraction(double percentile);

    /** Percentiles at which rings are drawn and labelled, ascending; the last one is 100. */
    List<Double> rings();

    /** Equal steps: 25 / 50 / 75 / 100. */
    static RadarScale linear() {
        return new PiecewiseRadarScale("Linear 0-100", "Linear: the distance from the centre is the percentile.",
                new double[]{0, 100}, new double[]{0, 1}, List.of(25.0, 50.0, 75.0, 100.0));
    }

    /** 0-90 on the inner 40% of the radius, 90-100 on the outer 60% (6x zoom on the top 10%). */
    static RadarScale topZoom() {
        return new PiecewiseRadarScale("Zoom on top 10%",
                "Zoomed: 0-90 fills the inner 40% of the radius, 90-100 the outer 60%. Rings at 50, 90, 95 and 100.",
                new double[]{0, 90, 100}, new double[]{0, 0.4, 1}, List.of(50.0, 90.0, 95.0, 100.0));
    }
}
