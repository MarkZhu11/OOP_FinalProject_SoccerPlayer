package com.oopfp.football.model;

/** Statistic groups: the six profile groups first, then the extra ones. Declaration order is display order. */
public enum StatCategory {
    SCORING("Scoring"),
    CREATING("Creating"),
    PASSING("Passing"),
    CARRYING("Carrying"),
    AERIAL("Aerial"),
    DEFENDING("Defending"),
    RATIO("Ratios"),
    DISCIPLINE("Discipline"),
    BALL_SECURITY("Ball security");

    private final String label;

    StatCategory(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
