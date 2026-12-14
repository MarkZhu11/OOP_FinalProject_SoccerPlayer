package com.oopfp.football.service.form;

import com.oopfp.football.model.Player;
import com.oopfp.football.model.Season;

import java.util.List;

/** The form line of UC7: one season, match by match. */
public record FormSeries(Player player, Season season, FormMetric metric, int window, List<FormPoint> points) {

    public FormSeries {
        points = List.copyOf(points);
    }

    /** Sum of the metric over the season's matches that have a value. */
    public double total() {
        return points.stream().filter(p -> p.value().isPresent()).mapToDouble(p -> p.value().getAsDouble()).sum();
    }
}
