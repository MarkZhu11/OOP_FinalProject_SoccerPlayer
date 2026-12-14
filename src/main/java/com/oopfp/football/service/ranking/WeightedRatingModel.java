package com.oopfp.football.service.ranking;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.model.StatCategory;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.service.PercentileTable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Rating = weighted average of group scores; a group score is the mean percentile of the group's statistics
 * this season has. Needs a qualified season with event data. A group with no statistic for the season is left
 * out and the other weights are rescaled, so the rating stays on 0-100.
 */
public class WeightedRatingModel implements RatingModel {

    private final RatingWeights weights;
    private final PercentileTable percentiles;
    private final Map<StatCategory, List<StatDefinition>> statsByGroup = new EnumMap<>(StatCategory.class);

    public WeightedRatingModel(RatingWeights weights, PercentileTable percentiles, StatCatalog catalog) {
        this.weights = Objects.requireNonNull(weights, "weights");
        this.percentiles = Objects.requireNonNull(percentiles, "percentiles");
        for (StatCategory c : RatingWeights.GROUPS) {
            statsByGroup.put(c, catalog.byCategory(c));
        }
    }

    public RatingWeights weights() {
        return weights;
    }

    @Override
    public String name() {
        return weights.name();
    }

    @Override
    public Map<StatCategory, Double> groupScores(PlayerSeason ps) {
        Map<StatCategory, Double> out = new EnumMap<>(StatCategory.class);
        if (!ps.isQualified() || !ps.hasEventData()) {
            return out;
        }
        statsByGroup.forEach((group, stats) -> {
            double sum = 0;
            int n = 0;
            for (StatDefinition s : stats) {
                OptionalDouble p = percentiles.percentile(ps, s);
                if (p.isPresent()) {
                    sum += p.getAsDouble();
                    n++;
                }
            }
            if (n > 0) {
                out.put(group, sum / n);
            }
        });
        return out;
    }

    @Override
    public OptionalDouble score(PlayerSeason ps) {
        Map<StatCategory, Double> groups = groupScores(ps);
        if (groups.isEmpty()) {
            return OptionalDouble.empty();
        }
        double total = 0, weightSum = 0;
        for (Map.Entry<StatCategory, Double> e : groups.entrySet()) {
            double w = weights.share(e.getKey());
            total += w * e.getValue();
            weightSum += w;
        }
        return weightSum == 0 ? OptionalDouble.empty() : OptionalDouble.of(total / weightSum);
    }
}
