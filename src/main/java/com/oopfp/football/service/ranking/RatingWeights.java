package com.oopfp.football.service.ranking;

import com.oopfp.football.model.StatCategory;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The weight of each profile group in a custom rating (UC2). Immutable; made only through {@link Builder},
 * which keeps every weight between {@value #MIN} and {@value #MAX} and normalises them to sum to 1.
 * {@link #toBuilder()} starts a builder from an existing setting, e.g. a preset.
 */
public final class RatingWeights {

    public static final double MIN = 0.5;
    public static final double MAX = 3.0;
    public static final double DEFAULT = 1.0;
    /** The six profile groups that can be weighted. */
    public static final List<StatCategory> GROUPS = List.of(StatCategory.SCORING, StatCategory.CREATING,
            StatCategory.PASSING, StatCategory.CARRYING, StatCategory.AERIAL, StatCategory.DEFENDING);

    private final String name;
    private final Map<StatCategory, Double> raw;
    private final Map<StatCategory, Double> normalised;

    private RatingWeights(Builder b) {
        this.name = b.name;
        this.raw = Collections.unmodifiableMap(new EnumMap<>(b.weights));
        double sum = raw.values().stream().mapToDouble(Double::doubleValue).sum();
        Map<StatCategory, Double> n = new EnumMap<>(StatCategory.class);
        raw.forEach((c, w) -> n.put(c, w / sum));
        this.normalised = Collections.unmodifiableMap(n);
    }

    public String name() {
        return name;
    }

    /** The weight as the user set it (0.5 - 3.0). */
    public double raw(StatCategory c) {
        return raw.getOrDefault(c, 0.0);
    }

    /** The share of the total (all shares sum to 1). */
    public double share(StatCategory c) {
        return normalised.getOrDefault(c, 0.0);
    }

    public Map<StatCategory, Double> shares() {
        return normalised;
    }

    /** A builder pre-filled with these weights. */
    public Builder toBuilder() {
        Builder b = new Builder(name);
        raw.forEach(b::weight);
        return b;
    }

    @Override
    public String toString() {
        return name + " " + raw;
    }

    /** Fluent, validating builder. Groups not set keep the default weight 1.0. */
    public static final class Builder {

        private String name;
        private final Map<StatCategory, Double> weights = new EnumMap<>(StatCategory.class);

        public Builder(String name) {
            name(name);
            GROUPS.forEach(c -> weights.put(c, DEFAULT));
        }

        public Builder name(String name) {
            this.name = Objects.requireNonNull(name, "name").isBlank() ? "Custom" : name;
            return this;
        }

        /** @throws IllegalArgumentException for a group that cannot be weighted or a weight outside 0.5 - 3.0 */
        public Builder weight(StatCategory group, double weight) {
            if (!GROUPS.contains(group)) {
                throw new IllegalArgumentException(group + " cannot be weighted");
            }
            if (!(weight >= MIN && weight <= MAX)) {
                throw new IllegalArgumentException("weight of " + group.label() + " must be between " + MIN + " and "
                        + MAX + ", was " + weight);
            }
            weights.put(group, weight);
            return this;
        }

        public RatingWeights build() {
            return new RatingWeights(this);
        }
    }
}
