package com.oopfp.football.model.shot;

/**
 * A location in metres on a 105 x 68 pitch. The shooting team attacks towards x = 105; y = 0 is the left
 * touchline seen from the shooter. The goal centre is (105, 34).
 */
public record PitchPoint(double x, double y) {

    public static final double LENGTH = 105.0;
    public static final double WIDTH = 68.0;

    public PitchPoint {
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new IllegalArgumentException("location must be finite");
        }
    }

    /** Distance to the centre of the goal, in metres. */
    public double distanceToGoal() {
        return Math.hypot(LENGTH - x, WIDTH / 2 - y);
    }
}
