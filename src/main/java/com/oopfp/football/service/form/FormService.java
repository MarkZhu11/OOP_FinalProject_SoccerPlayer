package com.oopfp.football.service.form;

import com.oopfp.football.model.Appearance;
import com.oopfp.football.model.Player;
import com.oopfp.football.model.Season;
import com.oopfp.football.repository.AppearanceRepository;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;

/** UC7 form line: match-by-match values and a rolling average (default: last 5 matches). */
public class FormService {

    public static final int DEFAULT_WINDOW = 5;

    private final AppearanceRepository appearances;

    public FormService(AppearanceRepository appearances) {
        this.appearances = Objects.requireNonNull(appearances, "appearances");
    }

    /** @throws IllegalArgumentException when window < 1 */
    public FormSeries form(Player player, Season season, FormMetric metric, int window) {
        if (window < 1) {
            throw new IllegalArgumentException("window must be at least 1");
        }
        Deque<Double> last = new ArrayDeque<>();
        double sum = 0;
        List<FormPoint> points = new ArrayList<>();
        for (Appearance a : appearances.findByPlayerSeason(player.getId(), season)) {
            OptionalDouble v = metric.of(a);
            if (v.isPresent()) {
                last.addLast(v.getAsDouble());
                sum += v.getAsDouble();
                if (last.size() > window) {
                    sum -= last.removeFirst();
                }
                points.add(new FormPoint(a, v, OptionalDouble.of(sum / last.size())));
            } else {
                points.add(new FormPoint(a, v, OptionalDouble.empty()));
            }
        }
        return new FormSeries(player, season, metric, window, points);
    }

    /** The metrics that have at least one value for this player in this season (the GUI's metric list). */
    public List<FormMetric> availableMetrics(Player player, Season season) {
        List<Appearance> apps = appearances.findByPlayerSeason(player.getId(), season);
        return Arrays.stream(FormMetric.values())
                .filter(m -> !m.isEventOnly() || apps.stream().anyMatch(a -> m.of(a).isPresent()))
                .toList();
    }
}
