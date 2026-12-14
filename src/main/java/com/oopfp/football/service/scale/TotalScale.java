package com.oopfp.football.service.scale;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatDefinition;

import java.util.OptionalDouble;

/** The stored season value. */
public class TotalScale implements ScaleStrategy {

    @Override
    public String name() {
        return "Total";
    }

    @Override
    public OptionalDouble apply(PlayerSeason ps, StatDefinition stat) {
        return ps.value(stat);
    }
}
