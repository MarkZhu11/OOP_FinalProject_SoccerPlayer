package com.oopfp.football.service.scale;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.model.StatKind;

import java.util.OptionalDouble;
import java.util.OptionalLong;

/**
 * Value for money: a COUNT statistic per €1m of the season's market value, e.g. goals per €1m. Empty for
 * RATIO statistics and when the market value is unknown or 0.
 */
public class PerMillionValueScale implements ScaleStrategy {

    @Override
    public String name() {
        return "Per €1m value";
    }

    @Override
    public OptionalDouble apply(PlayerSeason ps, StatDefinition stat) {
        if (stat.getKind() != StatKind.COUNT) {
            return OptionalDouble.empty();
        }
        OptionalLong value = ps.getMarketValueEur();
        OptionalDouble total = ps.value(stat);
        if (value.isEmpty() || value.getAsLong() <= 0 || total.isEmpty()) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(total.getAsDouble() / (value.getAsLong() / 1_000_000.0));
    }
}
