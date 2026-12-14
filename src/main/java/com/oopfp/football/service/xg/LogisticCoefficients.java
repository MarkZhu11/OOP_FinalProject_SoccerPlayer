package com.oopfp.football.service.xg;

import com.oopfp.football.model.shot.DataSource;
import com.oopfp.football.model.shot.Situation;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * The logistic xG coefficients of each source (xg_logistic_coefficients.csv: source, term, coefficient).
 * Situation "assisted" is the baseline (coefficient 0). Immutable once built.
 */
public final class LogisticCoefficients {

    /** The coefficients of one source. */
    public record Terms(double intercept, double logDistance, double angle, double header, double headerXLogDistance,
                        Map<Situation, Double> situations) {

        public Terms {
            situations = Map.copyOf(situations);
        }

        /** 0 for the baseline (assisted) and for penalties (not modelled). */
        public double situation(Situation s) {
            return situations.getOrDefault(s, 0.0);
        }
    }

    private final Map<DataSource, Terms> bySource;

    private LogisticCoefficients(Map<DataSource, Terms> bySource) {
        this.bySource = Map.copyOf(bySource);
    }

    public boolean hasSource(DataSource source) {
        return bySource.containsKey(source);
    }

    /** @throws IllegalArgumentException when the source has no coefficients */
    public Terms forSource(DataSource source) {
        Terms t = bySource.get(source);
        if (t == null) {
            throw new IllegalArgumentException("no xG coefficients for " + source);
        }
        return t;
    }

    /** Collects (source, term, value) triples, then {@link #build()} checks every required term is there. */
    public static final class Builder {

        private static final String[] REQUIRED = {"intercept", "log_distance", "angle", "header", "header_x_log_distance"};
        private final Map<DataSource, Map<String, Double>> raw = new EnumMap<>(DataSource.class);

        public Builder add(DataSource source, String term, double value) {
            Objects.requireNonNull(source, "source");
            if (!Double.isFinite(value)) {
                throw new IllegalArgumentException(term + " is not finite");
            }
            raw.computeIfAbsent(source, s -> new HashMap<>()).put(term, value);
            return this;
        }

        /** @throws IllegalArgumentException when a source lacks a required term or names an unknown situation */
        public LogisticCoefficients build() {
            if (raw.isEmpty()) {
                throw new IllegalArgumentException("no coefficients");
            }
            Map<DataSource, Terms> out = new EnumMap<>(DataSource.class);
            raw.forEach((source, m) -> {
                for (String r : REQUIRED) {
                    if (!m.containsKey(r)) {
                        throw new IllegalArgumentException(source + " lacks " + r);
                    }
                }
                Map<Situation, Double> sit = new EnumMap<>(Situation.class);
                m.forEach((term, v) -> {
                    if (term.startsWith("situation_")) {
                        sit.put(situationOf(term.substring("situation_".length())), v);
                    }
                });
                out.put(source, new Terms(m.get("intercept"), m.get("log_distance"), m.get("angle"), m.get("header"),
                        m.get("header_x_log_distance"), sit));
            });
            return new LogisticCoefficients(out);
        }

        private static Situation situationOf(String code) {
            for (Situation s : Situation.values()) {
                if (s.code().equals(code)) {
                    return s;
                }
            }
            throw new IllegalArgumentException("unknown situation: " + code);
        }
    }
}
