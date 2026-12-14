package com.oopfp.football.service;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.model.StatDefinition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * UC4: percentile series on the radar axes. Only qualified seasons with event data are drawn. A season may miss a
 * few axes (finishing needs 3.0+ npxG); it is drawn without them as long as {@link #MIN_AXES} axes have a value.
 */
public class RadarService {

    /** Fewer axes than this do not make a shape worth comparing. */
    public static final int MIN_AXES = 3;

    private final StatCatalog catalog;
    private final PercentileTable table;

    public RadarService(StatCatalog catalog, PercentileTable table) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.table = Objects.requireNonNull(table, "table");
    }

    public RadarData build(List<PlayerSeason> players) {
        List<StatDefinition> axes = catalog.radarAxes();
        Map<String, double[]> series = new LinkedHashMap<>();
        Map<String, String> excluded = new LinkedHashMap<>();
        Map<String, List<String>> gaps = new LinkedHashMap<>();
        for (PlayerSeason ps : players) {
            String label = ps.label();
            if (!ps.hasEventData()) {
                excluded.put(label, "basic data only (no event statistics)");
                continue;
            }
            if (!ps.isQualified()) {
                excluded.put(label, "not qualified (attacking role, 900+ league minutes)");
                continue;
            }
            double[] values = new double[axes.size()];
            List<String> missing = new ArrayList<>();
            for (int i = 0; i < axes.size(); i++) {
                OptionalDouble p = table.percentile(ps, axes.get(i));
                values[i] = p.orElse(Double.NaN);
                if (p.isEmpty()) {
                    missing.add(axes.get(i).getLabel());
                }
            }
            if (axes.size() - missing.size() < MIN_AXES) {
                excluded.put(label, "no percentile for " + String.join(", ", missing));
                continue;
            }
            List<String> estimated = axes.stream().filter(stat -> ps.origin(stat).estimated())
                    .map(StatDefinition::getLabel).toList();
            if (!estimated.isEmpty()) {
                label += " (est. " + String.join(", ", estimated) + ")";
            }
            series.put(label, values);
            if (!missing.isEmpty()) {
                gaps.put(label, missing);
            }
        }
        return new RadarData(axes.stream().map(StatDefinition::getLabel).toList(), series, excluded, gaps);
    }
}
