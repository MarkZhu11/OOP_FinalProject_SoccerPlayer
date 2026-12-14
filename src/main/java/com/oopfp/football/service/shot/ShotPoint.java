package com.oopfp.football.service.shot;

import com.oopfp.football.model.shot.Shot;

import java.util.Objects;
import java.util.OptionalDouble;

/** One dot of a shot map: the shot and its xG under the chosen model (empty when the model cannot value it). */
public record ShotPoint(Shot shot, OptionalDouble xg) {

    public ShotPoint {
        Objects.requireNonNull(shot, "shot");
        Objects.requireNonNull(xg, "xg");
    }
}
