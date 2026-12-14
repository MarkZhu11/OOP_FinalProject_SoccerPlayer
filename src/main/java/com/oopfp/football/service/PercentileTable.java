package com.oopfp.football.service;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.model.StatDefinition;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

/**
 * Percentile among qualified player-seasons with the same season, role and metric origin.
 * Values are compared per 90 (COUNT statistics) or as stored (RATIO statistics).
 *
 * <p>Rule: percentile = 100 x (peers with a worse value) / (peers - 1), where peers include the player himself,
 * and "worse" respects {@link StatDefinition#isBetter}. So the best gets 100 and the worst 0, also for
 * lower-is-better statistics. Empty when the season is not qualified, the value is missing, or there are fewer
 * than 2 peers. Built once at startup; immutable.
 */
public final class PercentileTable {

    /** key "season|role|stat" -> the peers' values, sorted ascending */
    private final Map<String, double[]> byGroup;

    private PercentileTable(Map<String, double[]> byGroup) {
        this.byGroup = byGroup;
    }

    public static PercentileTable build(List<PlayerSeason> all, StatCatalog catalog) {
        Map<String, List<Double>> lists = new HashMap<>();
        for (PlayerSeason ps : all) {
            if (!ps.isQualified()) {
                continue;
            }
            for (StatDefinition stat : catalog.all()) {
                OptionalDouble v = ps.valuePer90(stat);
                if (v.isPresent()) {
                    lists.computeIfAbsent(key(ps, stat), k -> new ArrayList<>()).add(v.getAsDouble());
                }
            }
        }
        Map<String, double[]> sorted = new HashMap<>();
        lists.forEach((k, values) -> {
            double[] arr = values.stream().mapToDouble(Double::doubleValue).toArray();
            Arrays.sort(arr);
            sorted.put(k, arr);
        });
        return new PercentileTable(Map.copyOf(sorted));
    }

    public OptionalDouble percentile(PlayerSeason ps, StatDefinition stat) {
        if (!ps.isQualified()) {
            return OptionalDouble.empty();
        }
        OptionalDouble v = ps.valuePer90(stat);
        double[] peers = byGroup.get(key(ps, stat));
        if (v.isEmpty() || peers == null || peers.length < 2) {
            return OptionalDouble.empty();
        }
        double x = v.getAsDouble();
        int worse = stat.isHigherIsBetter() ? countBelow(peers, x) : peers.length - countAtOrBelow(peers, x);
        return OptionalDouble.of(100.0 * worse / (peers.length - 1));
    }

    private static String key(PlayerSeason ps, StatDefinition stat) {
        return ps.getSeason().startYear() + "|" + ps.getRole() + "|" + stat.getKey() + "|" + ps.origin(stat);
    }

    /** number of values strictly below x */
    private static int countBelow(double[] sorted, double x) {
        int lo = 0, hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (sorted[mid] < x) lo = mid + 1; else hi = mid;
        }
        return lo;
    }

    /** number of values at or below x */
    private static int countAtOrBelow(double[] sorted, double x) {
        int lo = 0, hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (sorted[mid] <= x) lo = mid + 1; else hi = mid;
        }
        return lo;
    }
}
