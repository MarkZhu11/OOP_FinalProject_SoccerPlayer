package com.oopfp.football.model;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A season, identified by the year it starts in (2015 = 2015-16). {@link #of(int)} returns one shared
 * instance per year, because hundreds of thousands of rows refer to only 11 seasons.
 */
public record Season(int startYear) implements Comparable<Season> {

    private static final Map<Integer, Season> POOL = new ConcurrentHashMap<>();

    /** The shared instance for this start year (created on first request). */
    public static Season of(int startYear) {
        return POOL.computeIfAbsent(startYear, Season::new);
    }

    /** "2015-16" */
    public String label() {
        return startYear + "-" + String.format("%02d", (startYear + 1) % 100);
    }

    @Override
    public int compareTo(Season other) {
        return Integer.compare(startYear, other.startYear);
    }

    @Override
    public String toString() {
        return label();
    }
}
