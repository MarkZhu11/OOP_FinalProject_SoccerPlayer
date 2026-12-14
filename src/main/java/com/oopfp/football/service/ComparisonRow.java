package com.oopfp.football.service;

import com.oopfp.football.model.StatDefinition;

import java.util.List;
import java.util.OptionalDouble;

/**
 * One statistic across the compared players.
 *
 * @param bestIndex first column holding the best value, or -1 when every value is missing
 */
public record ComparisonRow(StatDefinition stat, List<OptionalDouble> values, int bestIndex) {

    public ComparisonRow {
        values = List.copyOf(values);
    }

    /**
     * True when this column holds the best value of the row, ties included: two players with 7 goals are both
     * the best, so neither is shown as worse.
     */
    public boolean isBest(int column) {
        if (bestIndex < 0 || values.get(column).isEmpty()) {
            return false;
        }
        return Math.abs(values.get(column).getAsDouble() - values.get(bestIndex).getAsDouble()) < 1e-9;
    }
}
