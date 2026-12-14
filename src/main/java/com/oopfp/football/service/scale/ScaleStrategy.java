package com.oopfp.football.service.scale;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatDefinition;

import java.util.OptionalDouble;

/**
 * How a statistic is shown: season total, per 90, percentile or per €1m market value.
 * {@link #apply} returns empty instead of throwing when a value cannot be computed.
 */
public interface ScaleStrategy {

    /** Name shown in the GUI, e.g. "Per 90". */
    String name();

    OptionalDouble apply(PlayerSeason ps, StatDefinition stat);

    /** Whether a higher value of this statistic is better on this scale. */
    default boolean higherIsBetter(StatDefinition stat) {
        return stat.isHigherIsBetter();
    }
}
