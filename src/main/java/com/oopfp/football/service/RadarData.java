package com.oopfp.football.service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the radar chart of UC4 draws.
 *
 * @param axes     axis labels
 * @param series   PlayerSeason.label() -> one percentile (0-100) per axis; NaN where the axis has no value
 * @param excluded PlayerSeason.label() -> why it is not drawn
 * @param gaps     PlayerSeason.label() -> the axes it is drawn without
 */
public record RadarData(List<String> axes, Map<String, double[]> series, Map<String, String> excluded,
                        Map<String, List<String>> gaps) {

    /** At least 2 polygons are needed to draw a comparison. */
    public static final int MIN_SERIES = 2;

    public RadarData {
        axes = List.copyOf(axes);
        series = Collections.unmodifiableMap(new LinkedHashMap<>(series));
        excluded = Collections.unmodifiableMap(new LinkedHashMap<>(excluded));
        gaps = Collections.unmodifiableMap(new LinkedHashMap<>(gaps));
    }

    public boolean isDrawable() {
        return series.size() >= MIN_SERIES;
    }
}
