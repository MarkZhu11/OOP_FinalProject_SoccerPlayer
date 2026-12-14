package com.oopfp.football.service.scale;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatDefinition;

import java.util.OptionalDouble;

/** value / minutes x 90 for COUNT statistics; RATIO statistics unchanged; empty when minutes = 0. */
public class Per90Scale implements ScaleStrategy {

    @Override
    public String name() {
        return "Per 90";
    }

    @Override
    public OptionalDouble apply(PlayerSeason ps, StatDefinition stat) {
        return ps.valuePer90(stat);
    }
}
