package com.oopfp.football.service.xg;

import com.oopfp.football.model.shot.Shot;

import java.util.OptionalDouble;

/**
 * Handles what every model shares in {@link #xg} (penalties get a fixed value, the result must be a
 * probability) and leaves only {@link #nonPenaltyXg} to the subclass.
 */
public abstract class AbstractXgModel implements XgModel {

    /** xG of a penalty in every model (the pipeline's convention; observed conversion 2015-16: 0.75). */
    public static final double PENALTY_XG = 0.76;

    @Override
    public final OptionalDouble xg(Shot shot) {
        OptionalDouble v = shot.isPenalty() ? penaltyXg(shot) : nonPenaltyXg(shot);
        if (v.isPresent() && !(v.getAsDouble() >= 0.0 && v.getAsDouble() <= 1.0)) {
            throw new IllegalStateException(name() + " gave " + v.getAsDouble() + " for shot " + shot.getId());
        }
        return v;
    }

    protected OptionalDouble penaltyXg(Shot shot) {
        return OptionalDouble.of(PENALTY_XG);
    }

    /** xG of a shot that is not a penalty; empty when this model cannot value it. */
    protected abstract OptionalDouble nonPenaltyXg(Shot shot);
}
