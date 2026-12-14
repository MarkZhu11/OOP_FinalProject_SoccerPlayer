package com.oopfp.football.model;

import java.util.Objects;

/** Metadata of one statistic (one row of stat_definitions.csv). */
public class StatDefinition {

    private final String key;
    private final String label;
    private final StatCategory category;
    private final StatKind kind;
    private final boolean higherIsBetter;
    private final Availability availability;
    private final boolean radarAxis;
    private final String description;

    public StatDefinition(String key, String label, StatCategory category, StatKind kind, boolean higherIsBetter,
                          Availability availability, boolean radarAxis, String description) {
        this.key = Objects.requireNonNull(key, "key");
        this.label = Objects.requireNonNull(label, "label");
        this.category = Objects.requireNonNull(category, "category");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.higherIsBetter = higherIsBetter;
        this.availability = Objects.requireNonNull(availability, "availability");
        this.radarAxis = radarAxis;
        this.description = description == null ? "" : description;
    }

    /** True when value {@code a} is strictly better than {@code b} for this statistic. */
    public boolean isBetter(double a, double b) {
        return higherIsBetter ? a > b : a < b;
    }

    public String getKey() {
        return key;
    }

    public String getLabel() {
        return label;
    }

    public StatCategory getCategory() {
        return category;
    }

    public StatKind getKind() {
        return kind;
    }

    public boolean isHigherIsBetter() {
        return higherIsBetter;
    }

    public Availability getAvailability() {
        return availability;
    }

    public boolean isRadarAxis() {
        return radarAxis;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return key;
    }
}
