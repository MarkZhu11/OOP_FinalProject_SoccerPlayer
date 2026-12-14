package com.oopfp.football.service.shot;

/**
 * The one-line answer of UC10 to "lucky or good?": outside the middle 80% of the Poisson-binomial over the
 * shots' xG means clearly above or below expectation.
 */
public enum FinishingVerdict {
    ABOVE("Scored clearly more than his chances (would happen by luck less than 10% of the time)"),
    AS_EXPECTED("Scored about what his chances were worth"),
    BELOW("Scored clearly fewer than his chances (would happen by bad luck less than 10% of the time)"),
    TOO_FEW_SHOTS("Too few shots to judge");

    /** Two-sided threshold: below 10% on either side = "clearly". */
    public static final double THRESHOLD = 0.10;
    /** Fewer non-penalty shots than this: no verdict. */
    public static final int MIN_SHOTS = 10;

    private final String text;

    FinishingVerdict(String text) {
        this.text = text;
    }

    public String text() {
        return text;
    }

    /**
     * @param pAtLeast P(goals >= actual) under the model
     * @param pAtMost  P(goals <= actual) under the model
     */
    public static FinishingVerdict of(int shots, double pAtLeast, double pAtMost) {
        if (shots < MIN_SHOTS) {
            return TOO_FEW_SHOTS;
        }
        if (pAtLeast < THRESHOLD) {
            return ABOVE;
        }
        if (pAtMost < THRESHOLD) {
            return BELOW;
        }
        return AS_EXPECTED;
    }
}
