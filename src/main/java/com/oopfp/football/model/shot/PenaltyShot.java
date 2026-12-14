package com.oopfp.football.model.shot;

/**
 * A penalty kick. xG models give it a fixed value instead of using its location, and non-penalty statistics
 * leave it out. Everything that takes a {@link Shot} also accepts a PenaltyShot.
 */
public class PenaltyShot extends Shot {

    protected PenaltyShot(ShotData d) {
        super(d);
        if (d.situation() != Situation.PENALTY) {
            throw new IllegalArgumentException("a penalty shot must have situation PENALTY");
        }
    }

    @Override
    public boolean isPenalty() {
        return true;
    }
}
