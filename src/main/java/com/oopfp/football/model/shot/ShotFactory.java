package com.oopfp.football.model.shot;

/**
 * Creates shots: a {@link PenaltyShot} for a penalty, a plain {@link Shot} otherwise. Callers never decide the
 * subclass themselves.
 */
public final class ShotFactory {

    private ShotFactory() {
    }

    public static Shot create(ShotData data) {
        if (data.situation() == Situation.PENALTY) {
            return new PenaltyShot(data);
        }
        return new Shot(data);
    }
}
