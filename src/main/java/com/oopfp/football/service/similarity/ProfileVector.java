package com.oopfp.football.service.similarity;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.service.PercentileTable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

/** A player-season's percentiles on the radar axes, as a vector. */
public class ProfileVector {

    private final PercentileTable table;
    private final List<StatDefinition> axes;

    public ProfileVector(PercentileTable table, List<StatDefinition> axes) {
        this.table = Objects.requireNonNull(table, "table");
        this.axes = List.copyOf(axes);
    }

    /** One percentile per axis, or empty when any axis has no percentile (never filled with 0). */
    public Optional<double[]> of(PlayerSeason ps) {
        double[] v = new double[axes.size()];
        for (int i = 0; i < v.length; i++) {
            OptionalDouble p = table.percentile(ps, axes.get(i));
            if (p.isEmpty()) {
                return Optional.empty();
            }
            v[i] = p.getAsDouble();
        }
        return Optional.of(v);
    }

    public int dimension() {
        return axes.size();
    }
}
