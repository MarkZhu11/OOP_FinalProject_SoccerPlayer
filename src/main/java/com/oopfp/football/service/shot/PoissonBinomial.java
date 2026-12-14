package com.oopfp.football.service.shot;

/**
 * The exact distribution of the number of goals from independent shots with scoring chances p1..pn (each shot is
 * a coin flip with its own probability). Used to say how unusual a goal tally is for the chances a player had,
 * and to turn a match's shots into win / draw / loss probabilities.
 */
public final class PoissonBinomial {

    private PoissonBinomial() {
    }

    /** P(goals = k) for k = 0..n. @throws IllegalArgumentException for a chance outside [0, 1] */
    public static double[] distribution(double[] chances) {
        double[] f = new double[chances.length + 1];
        f[0] = 1.0;
        for (int i = 0; i < chances.length; i++) {
            double p = chances[i];
            if (!(p >= 0.0 && p <= 1.0)) {
                throw new IllegalArgumentException("chance must be in [0, 1]: " + p);
            }
            for (int k = i + 1; k >= 1; k--) {
                f[k] = f[k] * (1 - p) + f[k - 1] * p;
            }
            f[0] *= (1 - p);
        }
        return f;
    }

    /** P(goals >= k). */
    public static double atLeast(double[] chances, int k) {
        double[] f = distribution(chances);
        double s = 0;
        for (int i = Math.max(k, 0); i < f.length; i++) {
            s += f[i];
        }
        return Math.min(1.0, s);
    }

    /** P(goals <= k). */
    public static double atMost(double[] chances, int k) {
        double[] f = distribution(chances);
        double s = 0;
        for (int i = 0; i <= Math.min(k, f.length - 1); i++) {
            s += f[i];
        }
        return Math.min(1.0, s);
    }
}
