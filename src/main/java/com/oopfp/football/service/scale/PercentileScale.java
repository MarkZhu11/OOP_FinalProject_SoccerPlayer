package com.oopfp.football.service.scale;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.service.PercentileTable;

import java.util.Objects;
import java.util.OptionalDouble;

/** Percentile (0-100, 100 = best) among qualified peers; empty for basic or non-qualified seasons. */
public class PercentileScale implements ScaleStrategy {

    private final PercentileTable table;

    public PercentileScale(PercentileTable table) {
        this.table = Objects.requireNonNull(table, "table");
    }

    @Override
    public String name() {
        return "Percentile";
    }

    @Override
    public OptionalDouble apply(PlayerSeason ps, StatDefinition stat) {
        return table.percentile(ps, stat);
    }

    /** Percentiles are already oriented: 100 is always the best. */
    @Override
    public boolean higherIsBetter(StatDefinition stat) {
        return true;
    }
}
