package com.oopfp.football.ui;

import java.util.List;
import java.util.Objects;

/** A {@link RadarScale} that is linear between knots (percentile -> radius fraction), e.g. 0->0, 90->0.4, 100->1. */
public final class PiecewiseRadarScale implements RadarScale {

    private final String name;
    private final String description;
    private final double[] percentiles;
    private final double[] fractions;
    private final List<Double> rings;

    /**
     * @param percentiles knots, strictly ascending, from 0 to 100
     * @param fractions   radius at each knot, strictly ascending, from 0 to 1
     */
    public PiecewiseRadarScale(String name, String description, double[] percentiles, double[] fractions,
                               List<Double> rings) {
        this.name = Objects.requireNonNull(name);
        this.description = Objects.requireNonNull(description);
        if (percentiles.length < 2 || percentiles.length != fractions.length
                || percentiles[0] != 0 || percentiles[percentiles.length - 1] != 100
                || fractions[0] != 0 || fractions[fractions.length - 1] != 1) {
            throw new IllegalArgumentException("knots must run from (0, 0) to (100, 1)");
        }
        for (int i = 1; i < percentiles.length; i++) {
            if (percentiles[i] <= percentiles[i - 1] || fractions[i] <= fractions[i - 1]) {
                throw new IllegalArgumentException("knots must be strictly ascending");
            }
        }
        this.percentiles = percentiles.clone();
        this.fractions = fractions.clone();
        this.rings = List.copyOf(rings);
    }

    @Override
    public String name() { return name; }

    @Override
    public String description() { return description; }

    @Override
    public double fraction(double percentile) {
        double p = Math.max(0, Math.min(100, percentile));
        for (int i = 1; i < percentiles.length; i++) {
            if (p <= percentiles[i]) {
                double t = (p - percentiles[i - 1]) / (percentiles[i] - percentiles[i - 1]);
                return fractions[i - 1] + t * (fractions[i] - fractions[i - 1]);
            }
        }
        return 1;
    }

    @Override
    public List<Double> rings() { return rings; }

    @Override
    public String toString() { return name; }
}
