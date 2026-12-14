package com.oopfp.football.service;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.service.scale.ScaleStrategy;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;

/** UC4: builds the comparison table in the chosen scale and marks the best value of each row. */
public class ComparisonService {

    public static final int MIN_PLAYERS = 2;
    public static final int MAX_PLAYERS = 4;

    private final StatCatalog catalog;

    public ComparisonService(StatCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    /** @throws IllegalArgumentException for fewer than 2 or more than 4 player-seasons */
    public ComparisonResult compare(List<PlayerSeason> players, ScaleStrategy scale) {
        if (players.size() < MIN_PLAYERS || players.size() > MAX_PLAYERS) {
            throw new IllegalArgumentException(
                    "compare needs " + MIN_PLAYERS + "-" + MAX_PLAYERS + " players, got " + players.size());
        }
        List<ComparisonRow> rows = new ArrayList<>();
        for (StatDefinition stat : catalog.all()) {
            List<OptionalDouble> values = players.stream().map(ps -> scale.apply(ps, stat)).toList();
            rows.add(new ComparisonRow(stat, values, bestIndex(values, scale.higherIsBetter(stat))));
        }
        return new ComparisonResult(players, scale.name(), rows);
    }

    /** First column holding the best present value; -1 when none is present. */
    private static int bestIndex(List<OptionalDouble> values, boolean higherIsBetter) {
        int best = -1;
        for (int i = 0; i < values.size(); i++) {
            OptionalDouble v = values.get(i);
            if (v.isEmpty()) {
                continue;
            }
            if (best < 0) {
                best = i;
                continue;
            }
            double a = v.getAsDouble();
            double b = values.get(best).getAsDouble();
            if (higherIsBetter ? a > b : a < b) {
                best = i;
            }
        }
        return best;
    }
}
