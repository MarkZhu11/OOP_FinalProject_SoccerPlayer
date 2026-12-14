package com.oopfp.football.model.shot;

/** What happened to the shot. Wyscout does not tag blocked shots: there they count as OFF_TARGET. */
public enum ShotOutcome {
    GOAL("Goal"),
    SAVED("Saved"),
    BLOCKED("Blocked"),
    OFF_TARGET("Off target"),
    OTHER("Other");

    private final String label;

    ShotOutcome(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** A goal or a save. */
    public boolean isOnTarget() {
        return this == GOAL || this == SAVED;
    }
}
